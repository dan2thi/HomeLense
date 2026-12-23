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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:multiple;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
class HomesTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired HomeService homes;
    @jakarta.persistence.PersistenceContext jakarta.persistence.EntityManager em;
    @Test @org.springframework.transaction.annotation.Transactional
    void savesAndEditsProperty() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String cover="data:image/jpeg;base64,/9j/4AAQSkZJRgAB/9k=";
        String json="""
        {"address":"123 Sample","yearBuilt":2004,"propertyType":"House","zone":"America/Regina",
        "attributes":{"pool":"on","poolBy":"Company","poolCompany":"Test","sizeSqFt":"244.6"},"coverPhoto":"%s"}
        """.formatted(cover);
        var result=mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json").content(json))
            .andExpect(status().isOk()).andReturn();
        String id=result.getResponse().getContentAsString().replaceAll("[^0-9]","");
        em.flush();
        em.clear();
        mvc.perform(get("/api/state?houseId="+id)).andExpect(jsonPath("$.home.name").value("123 Sample"))
            .andExpect(jsonPath("$.home.coverPhoto").value(cover)).andExpect(jsonPath("$.home.attributes.poolCompany").value("Test"));
        long rev=((House)homes.state(Long.parseLong(id)).home()).revision;
        mvc.perform(post("/api/home?houseId="+id+"&rev="+rev).header("X-HomeLense","1").contentType("application/json")
             .content(json.replace(cover,"").replace("House","Condo").replace("\"pool\":\"on\",\"poolBy\":\"Company\",\"poolCompany\":\"Test\",","")))
             .andExpect(status().isOk());
        em.flush();
        em.clear();
        mvc.perform(get("/api/state?houseId="+id)).andExpect(jsonPath("$.home.attributes.poolCompany").doesNotExist())
            .andExpect(jsonPath("$.home.coverPhoto").doesNotExist()).andExpect(jsonPath("$.home.propertyType").value("Condo"))
            .andExpect(jsonPath("$.home.attributes.sizeSqFt").value("244.6"));
    }
    @Test void requiresAddressYearAndValidCover() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        for(String fields:new String[]{"\"yearBuilt\":2001","\"address\":\"Test\"","\"address\":\"Test\",\"yearBuilt\":2011,\"coverPhoto\":\"data:text/plain,invalid\""}){
            mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json")
                .content("{\"zone\":\"America/Regina\","+fields+"}")).andExpect(status().isBadRequest());
        }
    }
    @Test void twoHomesStaySeparate() throws Exception {
        var mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        mvc.perform(get("/api/homes")).andExpect(content().json("[]"));
        String json="""
        {"name":"First","address":"Demo Street","yearBuilt":2010,"propertyType":"Detached","zone":"America/Regina"}
        """;
        String task="""
        {"title":"Check furnace","groupName":"HVAC","due":"2027-06-01","intervalCount":1,"unitName":"months","timing":"floating"}
        """;
        mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json").content(json))
            .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json").content(json.replace("First","Second")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(2));
        for (long id : new long[]{1, 2}) {
            long revision = homes.state(id).home().revision;
            mvc.perform(post("/api/task?houseId="+id+"&rev="+revision).header("X-HomeLense","1")
                .contentType("application/json").content(id == 1 ? task : task.replace("furnace", "filter")))
                .andExpect(status().isOk());
        }
        mvc.perform(get("/api/homes")).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].tasks.length()").value(1)).andExpect(jsonPath("$[1].tasks[0].title").value("Check filter"))
            .andExpect(jsonPath("$[0].home.name").value("First")).andExpect(jsonPath("$[1].home.name").value("Second"));
        long rev=((House)homes.state(2).home()).revision;
        mvc.perform(post("/api/complete/1?houseId=2&rev="+rev).header("X-HomeLense","1").param("done","2025-01-01"))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/complete/2?houseId=2&rev="+rev).header("X-HomeLense","1").param("done","2025-01-01"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/homes")).andExpect(jsonPath("$[0].entries.length()").value(0))
            .andExpect(jsonPath("$[1].entries.length()").value(1));
    }
}
