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
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:records;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
@Transactional
class RecordsTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired com.dan.homelense.service.HomeService homes;
    @Test void movingApplianceMovesOnlyLinkedTasks() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String appliance = """
                {"name":"Vacuum","groupName":"Interior"}
                """;
        mvc.perform(post("/api/appliance?rev=0").header("X-HomeLense","1")
                .contentType("application/json").content(appliance)).andExpect(status().isOk());
        long id = homes.state(1).appliances().getFirst().id;
        String task = """
                {"title":"%s","groupName":"Exterior","applianceId":%s,"due":"2027-02-01",
                 "intervalCount":1,"unitName":"months","timing":"floating"}
                """;
        for (int i=1; i<=3; i++) {
            mvc.perform(post("/api/task?rev="+homes.state(1).home().revision).header("X-HomeLense","1")
                    .contentType("application/json").content(task.formatted("Job "+i,i==3 ? "null" : id)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.tasks[0].groupName").value("Interior"))
                .andExpect(jsonPath("$.tasks[1].groupName").value("Interior"));
        mvc.perform(post("/api/appliance?rev="+homes.state(1).home().revision).header("X-HomeLense","1")
                .contentType("application/json").content("""
                {"id":%d,"name":"Vacuum","groupName":"Laundry room"}
                """.formatted(id))).andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.tasks[0].groupName").value("Laundry room"))
                .andExpect(jsonPath("$.tasks[1].groupName").value("Laundry room"))
                .andExpect(jsonPath("$.tasks[2].groupName").value("Exterior"));
    }
    @Test void homeDetailsDoNotCreateTasksOrHistory() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String json="""
        {"name":"Cabin","zone":"America/Vancouver","address":"123 Sample","yearBuilt":2004}
        """;
        mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json").content(json))
            .andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.home.name").value("Cabin"))
            .andExpect(jsonPath("$.home.zone").value("America/Vancouver"))
            .andExpect(jsonPath("$.tasks").isEmpty()).andExpect(jsonPath("$.entries").isEmpty());
    }
    @Test void recordWithFile() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        mvc.perform(multipart("/api/record?rev=0").file(new MockMultipartFile("file","invoice.pdf","application/pdf","test".getBytes()))
            .header("X-HomeLense","1").param("recorded","2025-11-30").param("kind","Utilities")
            .param("category","Water").param("title","Water bill").param("amount","56.50").param("usageValue","11.5"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.records[0].title").value("Water bill"))
            .andExpect(jsonPath("$.records[0].usageValue").value(11.5)).andExpect(jsonPath("$.records[0].amount").value(56.5));
        mvc.perform(get("/api/record/1/file")).andExpect(content().string("test"));
    }
    @Test void invalidAmount() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        mvc.perform(multipart("/api/record?rev=0").header("X-HomeLense","1").param("recorded","2025-11-30")
            .param("kind","Utilities").param("title","Water").param("amount","-1")).andExpect(status().isBadRequest());
    }
}
