package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:groups;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class GroupRenameTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    ResultActions rename(String current, String replacement) throws Exception {
        long rev = db.queryForObject("select revision from house where id=1", Long.class);
        return mvc.perform(post("/api/home/group/rename?houseId=1&rev="+rev)
                .header("X-HomeLense","1").contentType("application/json").content("""
                {"currentName":"%s","newName":"%s"}
                """.formatted(current,replacement)));
    }

    @Test void renameEmptyAndPopulatedGroupsForOneHome() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        db.update("update house set configured=true where id=1");
        db.update("insert into house(name,zone,configured) values('Other','America/Regina',true)");
        rename("Exterior","Backyard").andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.home.groupNames.Exterior").value("Backyard"));
        rename("Backyard"," lawn ").andExpect(status().isBadRequest());
        rename("Backyard","  ").andExpect(status().isBadRequest());
        db.update("insert into appliance(id,house_id,name,group_name,retired) values(1,1,'Pump','Backyard',false)");
        db.update("insert into chore(id,house_id,appliance_id,title,group_name,unit_name,timing,interval_count,due,archived) values(1,1,1,'Clean','Backyard','months','fixed',1,current_date,false),(2,1,null,'Sweep','Backyard','months','fixed',1,current_date,false)");
        db.update("insert into service_entry(house_id,task_id,title,group_name,done,previous_due) values(1,1,'Clean','Backyard',current_date,current_date)");
        rename("Backyard"," Garden ").andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.home.groupNames.Exterior").value("Garden"))
            .andExpect(jsonPath("$.appliances[0].groupName").value("Garden"))
            .andExpect(jsonPath("$.tasks[0].groupName").value("Garden"))
            .andExpect(jsonPath("$.tasks[1].groupName").value("Garden"))
            .andExpect(jsonPath("$.entries[0].groupName").value("Garden"));
        mvc.perform(get("/api/state?houseId=2")).andExpect(jsonPath("$.home.groupNames").isEmpty());
        rename("Garden","Exterior").andExpect(status().isOk());
        mvc.perform(get("/api/state")).andExpect(jsonPath("$.home.groupNames").isEmpty());
    }
}
