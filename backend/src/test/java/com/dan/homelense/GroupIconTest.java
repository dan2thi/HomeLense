package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:icons;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class GroupIconTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    long revision() {
        return db.queryForObject("select revision from house where id=1", Long.class);
    }

    ResultActions upload(long home, long rev, String name, String mime, byte[] image) throws Exception {
        return mvc.perform(multipart("/api/home/group/icon?houseId="+home+"&rev="+rev)
                .file(new MockMultipartFile("file", "icon", mime, image))
                .param("groupName", name).header("X-HomeLense","1"));
    }

    void save(String path, String json) throws Exception {
        mvc.perform(post("/api/"+path+"?houseId=1&rev="+revision()).header("X-HomeLense","1")
                .contentType("application/json").content(json)).andExpect(status().isOk());
    }

    byte[] image(String format, int type) throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(480, 240, type), format, output);
        return output.toByteArray();
    }

    @Test void customIconsAreScopedValidatedAndFollowGroupLifetime() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        db.update("update house set configured=true where id=1");
        db.update("insert into house(name,zone,configured) values('Other','America/Regina',true)");
        save("home/group/rename", """
                {"currentName":"Exterior","newName":"Garden"}
                """);
        String task = """
                {"id":%s,"title":"Sweep","groupName":"%s","due":"2027-03-05",
                 "unitName":"months","intervalCount":1,"timing":"fixed"}
                """;
        save("task", task.formatted("null", "Shed"));
        long rev = revision();
        byte[] png = image("png", BufferedImage.TYPE_INT_ARGB);
        byte[] jpg = image("jpg", BufferedImage.TYPE_INT_RGB);
        upload(1, rev, "Interior", "image/png", png).andExpect(status().isBadRequest());
        upload(1, rev, " garden ", "image/png", png).andExpect(status().isBadRequest());
        upload(2, 0, "Shed", "image/png", png).andExpect(status().isNotFound());
        upload(1, rev, "Shed", "image/png", jpg).andExpect(status().isBadRequest());
        upload(1, rev, "Shed", "image/png", new byte[]{1}).andExpect(status().isBadRequest());
        upload(1, rev, "Shed", "image/gif", png).andExpect(status().isBadRequest());
        upload(1, rev, "Shed", "image/png", new byte[0]).andExpect(status().isBadRequest());
        upload(1, rev, "Shed", "image/png", new byte[5 * 1024 * 1024 + 1]).andExpect(status().isBadRequest());
        assertEquals(rev, revision());
        upload(1, rev, "Shed", "image/png", png).andExpect(status().isOk());
        upload(1, rev, "Shed", "image/jpeg", jpg).andExpect(status().isConflict());
        mvc.perform(get("/api/state?houseId=1")).andExpect(jsonPath("$.groupIcons[0].groupName").value("Shed"))
                .andExpect(jsonPath("$.groupIcons[0].bytes").doesNotExist());
        mvc.perform(get("/api/state?houseId=2")).andExpect(jsonPath("$.groupIcons").isEmpty());
        long id = db.queryForObject("select id from group_icon", Long.class);
        String url = "/api/home/group/icon/"+id+"?houseId=";
        mvc.perform(get(url+2)).andExpect(status().isNotFound());
        var bytes = mvc.perform(get(url+1)).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        var thumbnail = ImageIO.read(new ByteArrayInputStream(bytes));
        assertEquals(120, thumbnail.getWidth());
        assertEquals(60, thumbnail.getHeight());
        assertEquals(0, thumbnail.getRGB(0, 0));

        upload(1, revision(), "shed", "image/jpeg", jpg).andExpect(status().isOk());
        assertEquals(1, db.queryForObject("select count(*) from group_icon", Integer.class));
        save("home/group/rename", """
                {"currentName":"Shed","newName":"Workshop"}
                """);
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.groupIcons[0].groupName").value("Workshop"));
        var updated = mvc.perform(get(url+1)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertEquals(0xff000000, ImageIO.read(new ByteArrayInputStream(updated)).getRGB(0, 0));
        save("appliance", """
                {"name":"Drill","groupName":"Workshop"}
                """);
        save("task", task.formatted("1", "Interior"));
        mvc.perform(get(url+1)).andExpect(status().isOk());
        save("appliance", """
                {"id":1,"name":"Drill","groupName":"Interior"}
                """);
        mvc.perform(get(url+1)).andExpect(status().isNotFound());
        checkTaskDeletion(task, png);
    }

    private void checkTaskDeletion(String task, byte[] png) throws Exception {
        save("task", task.formatted("null", "Garage"));
        save("task", task.formatted("null", "Garage"));
        upload(1, revision(), "Garage", "image/png", png).andExpect(status().isOk());
        var ids = db.queryForList("select id from chore where house_id=1 and group_name='Garage' order by id", Long.class);
        String first = "task/" + ids.getFirst() + "/delete";
        long rev = revision();
        mvc.perform(post("/api/"+first+"?houseId=2&rev=0").header("X-HomeLense","1"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/"+first+"?houseId=1&rev="+(rev-1)).header("X-HomeLense","1"))
                .andExpect(status().isConflict());
        assertEquals(rev, revision());
        assertEquals(0, db.queryForObject("select revision from house where id=2", Long.class));
        save(first, "{}");
        assertEquals(1, db.queryForObject("select count(*) from group_icon where group_name='Garage'", Integer.class));
        save("task/" + ids.getLast() + "/delete", "{}");
        assertEquals(0, db.queryForObject("select count(*) from group_icon where group_name='Garage'", Integer.class));
    }
}
