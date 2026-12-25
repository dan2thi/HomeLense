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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:groupdeletion;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class GroupDeletionTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    ResultActions remove(long houseId, long rev, String group) throws Exception {
        return mvc.perform(post("/api/home/group/delete?houseId=" + houseId + "&rev=" + rev)
                .header("X-HomeLense", "1").contentType("application/json")
                .content("{\"groupName\":\"" + group + "\"}"));
    }

    long revision() {
        return db.queryForObject("select revision from house where id=1", Long.class);
    }

    @Test void deletesOnlyEmptyGroupsAndPreservesOtherHomesAndHistory() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        remove(1, 0, "Lawn").andExpect(status().isNotFound());
        db.update("update house set configured=true where id=1");
        db.update("insert into house(name,zone,configured) values('Other','America/Regina',true)");
        db.update("insert into home_group_names values(1,'Exterior','Garden')");
        db.update("""
                insert into appliance(house_id,name,group_name,retired) values
                (1,'Pump','Plumbing',false),(1,'Dryer','Laundry room',true),(1,'Saw','Workshop',false)
                """);
        db.update("""
                insert into chore(house_id,title,group_name,unit_name,timing,interval_count,due,archived,last_done)
                values(1,'Test','Safety','months','fixed',1,current_date,false,null),
                      (1,'Stored','Interior','months','fixed',1,current_date,true,null),
                      (1,'Completed','Electrical','once','fixed',1,current_date,true,current_date),
                      (2,'Mow','Lawn','weeks','fixed',1,current_date,false,null)
                """);
        db.update("""
                insert into service_entry(house_id,task_id,title,group_name,done,previous_due)
                values(1,1,'Test','Garden',current_date,current_date)
                """);
        long rev = revision();
        for (String group : new String[]{"Safety","interior","Electrical","PLUMBING","Laundry room","Workshop"}) {
            remove(1, rev, group).andExpect(status().isBadRequest());
        }
        remove(1, rev, "Exterior").andExpect(status().isNotFound());
        remove(2, 0, "Garden").andExpect(status().isNotFound());
        remove(1, rev, "  ").andExpect(status().isBadRequest());
        assertEquals(rev, revision());
        remove(1, rev, " garden ").andExpect(status().isOk());
        remove(1, rev, "Lawn").andExpect(status().isConflict());
        remove(1, revision(), "Garden").andExpect(status().isNotFound());
        remove(1, revision(), "Lawn").andExpect(status().isOk());
        mvc.perform(get("/api/state?houseId=1"))
                .andExpect(jsonPath("$.home.groupNames.Exterior").value(""))
                .andExpect(jsonPath("$.home.groupNames.Lawn").value(""))
                .andExpect(jsonPath("$.entries[0].groupName").value("Garden"))
                .andExpect(jsonPath("$.tasks.length()").value(3))
                .andExpect(jsonPath("$.appliances.length()").value(3));
        mvc.perform(get("/api/state?houseId=2")).andExpect(jsonPath("$.home.groupNames").isEmpty())
                .andExpect(jsonPath("$.tasks[0].groupName").value("Lawn"));
    }
}
