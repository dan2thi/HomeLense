package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:attachments;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class ServiceAttachmentTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;

    @Test void saveMultipleFilesDownloadAndUndo() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String task = """
                {"title":"Filter","groupName":"Interior","due":"2024-01-20","intervalCount":1,
                 "unitName":"months","timing":"floating"}
                """;
        mvc.perform(post("/api/task?rev=0").header("X-HomeLense","1").contentType("application/json")
                .content(task)).andExpect(status().isOk());
        var photo = new MockMultipartFile("attachments","filter.jpg","image/jpeg",new byte[]{1,2,3});
        var invoice = new MockMultipartFile("attachments","invoice.pdf","application/pdf",new byte[]{4,5,6});
        mvc.perform(multipart("/api/complete/1?rev=1").file(photo)
                .file(new MockMultipartFile("attachments","bad.exe","application/octet-stream",new byte[]{1}))
                .header("X-HomeLense","1").param("done","2024-01-20"))
                .andExpect(status().isBadRequest());
        assertEquals(0, db.queryForObject("select count(*) from service_entry",Integer.class));

        mvc.perform(multipart("/api/complete/1?rev=1").file(photo).file(invoice)
                .header("X-HomeLense","1").param("done","2024-01-20")).andExpect(status().isOk());
        mvc.perform(get("/api/state"))
                .andExpect(jsonPath("$.entries[0].attachments.length()").value(2))
                .andExpect(jsonPath("$.entries[0].attachments[0].fileName").value("filter.jpg"))
                .andExpect(jsonPath("$.entries[0].attachments[1].fileName").value("invoice.pdf"))
                .andExpect(jsonPath("$.entries[0].attachments[0].bytes").doesNotExist());
        long first = db.queryForObject("select id from service_attachment where file_name='filter.jpg'",Long.class);
        long second = db.queryForObject("select id from service_attachment where file_name='invoice.pdf'",Long.class);
        mvc.perform(get("/api/files/1/"+first)).andExpect(content().bytes(photo.getBytes()));
        mvc.perform(get("/api/files/1/"+second)).andExpect(content().bytes(invoice.getBytes()));
        mvc.perform(get("/api/files/1/"+first+"?houseId=2")).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/2/"+first)).andExpect(status().isNotFound());
        mvc.perform(post("/api/undo/1?rev=2").header("X-HomeLense","1")).andExpect(status().isOk());
        assertEquals(0, db.queryForObject("select count(*) from service_attachment",Integer.class));
        mvc.perform(get("/api/files/1/"+second)).andExpect(status().isNotFound());
    }
}
