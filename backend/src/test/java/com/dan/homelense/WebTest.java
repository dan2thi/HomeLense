package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import com.dan.homelense.service.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.dto.*;
import org.springframework.test.context.ActiveProfiles;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.mock.web.MockMultipartFile;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:webdb;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","homelense.peer=172.30.32.2"})
class WebTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Test void viaIngress() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        org.springframework.test.web.servlet.request.RequestPostProcessor supervisor=r->{r.setRemoteAddr("172.30.32.2");return r;};
        mvc.perform(get("/api/state").header("X-Forwarded-For","172.30.32.2")).andExpect(status().isForbidden());
        if (context.getResource("classpath:/static/index.html").exists()) {
            mvc.perform(get("/index.html").with(supervisor)).andExpect(status().isOk());
            mvc.perform(get("/assets/homelense.js").with(supervisor)).andExpect(status().isOk());
        }
        mvc.perform(post("/api/home?rev=0").with(supervisor)).andExpect(status().isForbidden());
        mvc.perform(get("/api/state").with(supervisor)).andExpect(status().isOk()).andExpect(jsonPath("$.home.revision").value(0));
        String json="""
        {"name":"Test","zone":"America/Regina","details":""}
        """;
        String task="""
        {"title":"Check filter","groupName":"HVAC",
        "due":"2024-02-29","intervalCount":1,"unitName":"years","timing":"fixed"}
        """;
        mvc.perform(post("/api/home?rev=0").with(supervisor).header("X-HomeLense","1").contentType("application/json").content(json))
            .andExpect(status().isOk());
        mvc.perform(post("/api/home?rev=0").with(supervisor).header("X-HomeLense","1").contentType("application/json").content(json))
            .andExpect(status().isConflict());
        mvc.perform(post("/api/appliance?rev=1").with(supervisor).header("X-HomeLense","1")
            .contentType("application/json").content("{\"name\":\"Furnace\",\"groupName\":\"Basement\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/task?rev=2").with(supervisor).header("X-HomeLense","1")
            .contentType("application/json").content(task)).andExpect(status().isOk());
        mvc.perform(multipart("/api/complete/1?rev=3").file(new MockMultipartFile("file","proof.jpg","image/jpeg","receipt".getBytes()))
            .with(supervisor).header("X-HomeLense","1").param("done","2024-03-01").param("cost","39.95")).andExpect(status().isOk());
        mvc.perform(get("/api/state").with(supervisor)).andExpect(jsonPath("$.home.revision").value(4))
            .andExpect(jsonPath("$.tasks[0].due").value("2025-02-28")).andExpect(jsonPath("$.entries[0].cost").value(39.95))
            .andExpect(jsonPath("$.appliances[0].name").value("Furnace"));
        mvc.perform(get("/api/files/1").with(supervisor)).andExpect(content().string("receipt"));
    }
}
