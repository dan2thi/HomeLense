package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:deletion;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class HomeDeletionTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;

    @Test void deleteOnlySelectedHomeAndAllowRecreation() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String home = """
            {"address":"Sample","yearBuilt":2000,"zone":"America/Regina","attributes":{"pets":"on"}}
            """;
        for (long id : new long[]{1,2}) {
            mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json").content(home))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
            db.update("insert into appliance(id,house_id,name,group_name,retired) values(?,?,'Pump','Plumbing',false)",id,id);
            db.update("insert into chore(id,house_id,appliance_id,title,group_name,unit_name,timing,interval_count,due,archived) values(?,?,?,'Clean','Plumbing','months','fixed',1,current_date,false)",id,id,id);
            db.update("insert into service_entry(id,house_id,task_id,appliance_id,title,group_name,done,previous_due) values(?,?,?,?,'Clean','Plumbing',current_date,current_date)",id,id,id,id);
            db.update("insert into home_record(id,house_id,kind,title,recorded,archived) values(?,?,'Documents','Bill',current_date,false)",id,id);
            db.update("insert into receipt(id,file_bytes) values(?,?)",id,new byte[]{1});
            db.update("insert into service_attachment(entry_id,file_name,file_bytes) values(?,'photo.jpg',?)",id,new byte[]{3});
            db.update("insert into record_file(id,content) values(?,?)",id,new byte[]{2});
            db.update("insert into group_icon(house_id,group_name,file_bytes) values(?,'Workshop',?)",id,new byte[]{3});
        }
        mvc.perform(delete("/api/homes/1?rev=0")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/homes/1?rev=100").header("X-HomeLense","1")).andExpect(status().isConflict());
        assertEquals(2, db.queryForObject("select count(*) from receipt",Integer.class));
        for (long id : new long[]{1,2}) {
            long rev = db.queryForObject("select revision from house where id=?",Long.class,id);
            mvc.perform(delete("/api/homes/"+id+"?rev="+rev).header("X-HomeLense","1")).andExpect(status().isNoContent());
            for (String table : new String[]{"house","house_attributes","group_icon","appliance","chore","service_entry","receipt","service_attachment","home_record","record_file"}) {
                assertEquals(2-id, db.queryForObject("select count(*) from "+table,Long.class),table);
            }
            mvc.perform(get("/api/state?houseId="+id)).andExpect(status().isNotFound());
        }
        mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json").content(home))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3));
    }
}
