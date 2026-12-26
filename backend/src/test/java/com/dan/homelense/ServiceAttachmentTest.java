package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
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
        var jpeg = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(16, 12, BufferedImage.TYPE_INT_RGB), "jpeg", jpeg);
        var photo = new MockMultipartFile("attachments","filter.jpg","image/jpeg",jpeg.toByteArray());
        var pdf = new ByteArrayOutputStream();
        try (var document = new PDDocument()) {
            document.addPage(new PDPage(new PDRectangle(100, 150)));
            document.addPage(new PDPage(new PDRectangle(150, 100)));
            document.save(pdf);
        }
        var invoice = new MockMultipartFile("attachments","invoice.pdf","application/pdf",pdf.toByteArray());
        mvc.perform(multipart("/api/complete/1?rev=1").file(photo)
                .file(new MockMultipartFile("attachments","bad.exe","application/octet-stream",new byte[]{1}))
                .header("X-HomeLense","1").param("done","2024-01-20"))
                .andExpect(status().isBadRequest());
        assertEquals(0, db.queryForObject("select count(*) from service_entry",Integer.class));

        mvc.perform(multipart("/api/complete/1?rev=1").file(photo).file(invoice)
                .header("X-HomeLense","1").param("done","2024-01-20")).andExpect(status().isOk());
        mvc.perform(post("/api/task/1/delete?houseId=1&rev=2").header("X-HomeLense","1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/state"))
                .andExpect(jsonPath("$.entries[0].attachments.length()").value(2))
                .andExpect(jsonPath("$.entries[0].attachments[0].fileName").value("filter.jpg"))
                .andExpect(jsonPath("$.entries[0].attachments[1].fileName").value("invoice.pdf"))
                .andExpect(jsonPath("$.entries[0].attachments[0].bytes").doesNotExist());
        long first = db.queryForObject("select id from service_attachment where file_name='filter.jpg'",Long.class);
        long second = db.queryForObject("select id from service_attachment where file_name='invoice.pdf'",Long.class);
        mvc.perform(get("/api/files/1/"+first)).andExpect(content().bytes(photo.getBytes()));
        mvc.perform(get("/api/files/1/"+second)).andExpect(content().bytes(invoice.getBytes()));
        mvc.perform(get("/api/files/1/"+first).param("previewPage","1"))
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("X-Preview-Pages","1"))
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andExpect(content().bytes(photo.getBytes()));
        for (int page : new int[]{1, 2}) {
            var response = mvc.perform(get("/api/files/1/"+second).param("previewPage",Integer.toString(page)))
                    .andExpect(content().contentType("image/png"))
                    .andExpect(header().string("X-Preview-Pages","2")).andReturn().getResponse();
            var rendered = ImageIO.read(new ByteArrayInputStream(response.getContentAsByteArray()));
            assertEquals(page == 1 ? 200 : 300, rendered.getWidth());
        }
        mvc.perform(get("/api/files/1/"+second).param("previewPage","3")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/files/1/"+second).param("previewPage","1").param("houseId","2"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/files/2/"+second).param("previewPage","1"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/files/1/"+first+"?houseId=2")).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/2/"+first)).andExpect(status().isNotFound());
        mvc.perform(post("/api/undo/1?rev=2").header("X-HomeLense","1")).andExpect(status().isOk());
        assertEquals(0, db.queryForObject("select count(*) from service_attachment",Integer.class));
        mvc.perform(get("/api/files/1/"+second)).andExpect(status().isNotFound());
        mvc.perform(post("/api/task/1/delete?houseId=1&rev=3").header("X-HomeLense","1"))
                .andExpect(status().isOk());
        assertEquals(0, db.queryForObject("select count(*) from chore", Integer.class));
    }
}
