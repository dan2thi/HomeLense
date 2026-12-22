package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:paint;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class PaintCatalogTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;
    private MockMvc mvc;
    private String query(long house) {
        return "?houseId="+house+"&rev="+db.queryForObject("select revision from house where id=?",Long.class,house);
    }
    private long count(String table) {
        return db.queryForObject("select count(*) from "+table,Long.class);
    }
    private long id(String table) {
        return db.queryForObject("select max(id) from "+table,Long.class);
    }
    private void json(String path, long house, String body) throws Exception {
        mvc.perform(post("/api/"+path+query(house)).header("X-HomeLense","1").contentType("application/json").content(body))
                .andExpect(status().isOk());
    }
    @Test void catalogRoomsMappingsPhotosAndDeletion() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        for (int i=1; i<=2; i++) {
            mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json")
                    .content("{\"address\":\"Test home "+i+"\",\"yearBuilt\":2000,\"zone\":\"America/Regina\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(i));
        }
        json("paint-room",1,"{\"name\":\"Master bedroom\",\"floorLabel\":\"First floor\",\"areaSqFt\":180.5,\"ceilingFt\":9}");
        long room=id("paint_room");
        json("paint-room",2,"{\"name\":\"Other home room\"}");

        var image = new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image,"png",out);
        byte[] bytes=out.toByteArray();
        var photo=new MockMultipartFile("photos","sample.png","image/png",bytes);
        var photo2=new MockMultipartFile("photos","label.png","image/png",bytes);
        var fake=new MockMultipartFile("photos","fake.png","image/png",new byte[]{1,2,3});
        mvc.perform(multipart("/api/paint"+query(1)).file(fake).header("X-HomeLense","1").param("nickname","Invalid"))
                .andExpect(status().isBadRequest());
        assertEquals(0,count("paint"));
        mvc.perform(multipart("/api/paint"+query(1)).file(photo).file(photo2).header("X-HomeLense","1")
                        .param("nickname","Off white").param("brand","Dulux").param("colorName","White")
                        .param("colorCode","1132").param("finish","Eggshell").param("notes","Two coats"))
                .andExpect(status().isOk());
        long paint=id("paint"); long photoId=id("paint_photo");
        mvc.perform(get("/api/paint/"+paint+"/photos/"+photoId+"?houseId=1"))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png")).andExpect(content().bytes(bytes));
        mvc.perform(get("/api/paint/"+paint+"/photos/"+photoId+"?houseId=2"))
                .andExpect(status().isNotFound());
        mvc.perform(multipart("/api/paint/"+paint+"/photos"+query(1)).file(photo).header("X-HomeLense","1"))
                .andExpect(status().isOk());
        assertEquals(3,count("paint_photo"));
        json("paint/"+paint+"/photos/"+photoId+"/delete",1,"{}");
        assertEquals(2,count("paint_photo"));

        mvc.perform(multipart("/api/paint"+query(2)).header("X-HomeLense","1").param("nickname","Other paint"))
                .andExpect(status().isOk());
        long otherPaint=id("paint");
        String mappings="[{\"paintId\":"+paint+",\"surface\":\"Walls\"},{\"paintId\":"+paint+
                ",\"surface\":\"Walls\",\"surfaceLabel\":\"Accent\"}]";
        json("paint-room/"+room+"/colors",1,mappings);
        mvc.perform(post("/api/paint-room/"+room+"/colors"+query(1)).header("X-HomeLense","1").contentType("application/json")
                        .content("[{\"paintId\":"+otherPaint+",\"surface\":\"Walls\"}]"))
                .andExpect(status().isNotFound());
        assertEquals(2,count("room_color"));
        mvc.perform(get("/api/state?houseId=1")).andExpect(jsonPath("$.rooms[0].colors.length()").value(2))
                .andExpect(jsonPath("$.rooms[0].colors[1].surfaceLabel").value("Accent"))
                .andExpect(jsonPath("$.paints[0].photos.length()").value(2))
                .andExpect(jsonPath("$.paints[0].photos[0].bytes").doesNotExist());
        mvc.perform(get("/api/state?houseId=2")).andExpect(jsonPath("$.rooms[0].colors.length()").value(0))
                .andExpect(jsonPath("$.paints[0].nickname").value("Other paint"));
        mvc.perform(post("/api/paint/"+paint+"/delete"+query(1)).header("X-HomeLense","1").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/paint"+query(1)).header("X-HomeLense","1").param("id",String.valueOf(paint))
                .param("nickname","Updated white").param("finish","Flat")).andExpect(status().isOk());
        json("paint-room",1,"{\"id\":"+room+",\"name\":\"Updated room\"}");
        mvc.perform(get("/api/state?houseId=1")).andExpect(jsonPath("$.rooms[0].name").value("Updated room"))
                .andExpect(jsonPath("$.paints[0].nickname").value("Updated white"))
                .andExpect(jsonPath("$.paints[0].photos.length()").value(2));
        json("paint-room/"+room+"/colors",1,"[]");
        assertEquals(0,count("room_color"));
        json("paint-room/"+room+"/colors",1,mappings);
        // Deleting a home with a mapped paint must cascade through its rooms, mappings and photos.
        mvc.perform(delete("/api/homes/1"+query(1)).header("X-HomeLense","1")).andExpect(status().isNoContent());
        assertEquals(1,count("paint_room"));
        assertEquals(1,count("paint"));
        assertEquals(0,count("room_color"));
        assertEquals(0,count("paint_photo"));
        json("paint/"+otherPaint+"/delete",2,"{}");
        json("paint-room/"+id("paint_room")+"/delete",2,"{}");
        assertEquals(0,count("paint_room"));
        assertEquals(0,count("paint"));
    }
}
