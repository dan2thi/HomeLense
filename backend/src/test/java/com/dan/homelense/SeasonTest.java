package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:season;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class SeasonTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;

    @Test void seasonalTaskSaveLogUndoAndClear() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String task = """
                {"title":"Water lawn","groupName":"Lawn","due":"2023-10-15","intervalCount":1,
                 "unitName":"months","timing":"floating","seasonMask":224}
                """;
        mvc.perform(post("/api/task?rev=0").header("X-HomeLense","1").contentType("application/json")
                .content(task.replace("224","4096"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/task?rev=0").header("X-HomeLense","1").contentType("application/json")
                .content(task)).andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.tasks[0].due").value("2024-06-15"))
                .andExpect(jsonPath("$.tasks[0].seasonMask").value(224));
        mvc.perform(post("/api/complete/1?rev=1").header("X-HomeLense","1").param("done","2024-09-15"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/complete/1?rev=1").header("X-HomeLense","1").param("done","2024-08-15"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.tasks[0].due").value("2025-06-15"));
        mvc.perform(post("/api/undo/1?rev=2").header("X-HomeLense","1")).andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.tasks[0].due").value("2024-06-15"));
        mvc.perform(post("/api/task?rev=3").header("X-HomeLense","1").contentType("application/json")
                .content(task.replace("224","0,\"id\":1"))).andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.tasks[0].due").value("2023-10-15"));
    }
}
