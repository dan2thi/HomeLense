package com.dan.homelense;

import com.dan.homelense.entity.ReferenceList;

import com.dan.homelense.config.Ingress;
import com.dan.homelense.service.HomeService;
import com.dan.homelense.service.SampleTaskService;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:samples;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class SampleTaskTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired SampleTaskService samples;
    @Autowired HomeService homes;

    @Test
    void managesSharedIdeasIndependentlyOfHomePlans() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String path = "/api/sample-tasks";
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/homes")).andExpect(content().json("[]"));
        mvc.perform(post(path).contentType("application/json").content("{\"title\":\"Inspect eaves\"}"))
                .andExpect(status().isForbidden());
        write(mvc, path, "{\"title\":\"   \"}").andExpect(status().isBadRequest());
        write(mvc, path, "{\"title\":\"" + "x".repeat(121) + "\"}").andExpect(status().isBadRequest());
        write(mvc, path, """
                {"title":"  Inspect eaves  ","notes":"  Look for gaps.  "}
                """).andExpect(status().isOk());
        var original = samples.list(ReferenceList.SAMPLE).getFirst();
        mvc.perform(get(path)).andExpect(jsonPath("$[0].title").value("Inspect eaves"))
                .andExpect(jsonPath("$[0].notes").value("Look for gaps."))
                .andExpect(jsonPath("$[0].intervalCount").doesNotExist())
                .andExpect(jsonPath("$[0].unitName").doesNotExist())
                .andExpect(jsonPath("$[0].revision").value(original.revision));

        String home = "{\"address\":\"%s\",\"yearBuilt\":2001,\"zone\":\"America/Regina\"}";
        write(mvc, "/api/homes", home.formatted("First test home")).andExpect(status().isOk());
        write(mvc, "/api/homes", home.formatted("Second test home")).andExpect(status().isOk());
        var registered = homes.homes();
        var first = registered.get(0).home();
        var second = registered.get(1).home();

        write(mvc, path, """
                {"id":%d,"revision":%d,"title":"Rejected edit","notes":"%s"}
                """.formatted(original.id, original.revision, "x".repeat(10001))).andExpect(status().isBadRequest());
        mvc.perform(get(path)).andExpect(jsonPath("$[0].title").value("Inspect eaves"))
                .andExpect(jsonPath("$[0].revision").value(original.revision));

        for (String invalid : new String[]{"\"intervalCount\":0,\"unitName\":\"years\"",
                "\"intervalCount\":3651,\"unitName\":\"weeks\"", "\"intervalCount\":1,\"unitName\":\"invalid\"",
                "\"intervalCount\":2", "\"unitName\":\"days\""}) {
            write(mvc, path, """
                    {"id":%d,"revision":%d,"title":"Invalid",%s}
                    """.formatted(original.id, original.revision, invalid)).andExpect(status().isBadRequest());
        }
        String update = """
                {"id":%d,"revision":%d,"title":"Check eaves before spring","intervalCount":2,"unitName":"years"}
                """.formatted(original.id, original.revision);
        write(mvc, path, update).andExpect(status().isOk());
        write(mvc, path, update).andExpect(status().isConflict());
        write(mvc, path, "{\"id\":" + original.id + ",\"title\":\"Missing revision\"}")
                .andExpect(status().isBadRequest());
        var updated = samples.list(ReferenceList.SAMPLE).getFirst();
        mvc.perform(get(path)).andExpect(jsonPath("$[0].title").value("Check eaves before spring"))
                .andExpect(jsonPath("$[0].intervalCount").value(2))
                .andExpect(jsonPath("$[0].unitName").value("years"))
                .andExpect(jsonPath("$[0].notes").value(""));

        mvc.perform(get("/api/homes"))
                .andExpect(jsonPath("$[0].home.revision").value(first.revision))
                .andExpect(jsonPath("$[1].home.revision").value(second.revision))
                .andExpect(jsonPath("$[0].tasks").isEmpty())
                .andExpect(jsonPath("$[1].tasks").isEmpty());
        mvc.perform(delete("/api/homes/" + first.id).param("rev", Long.toString(first.revision))
                .header("X-HomeLense", "1")).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(jsonPath("$[0].id").value(original.id));

        String removal = path + "/" + original.id + "/delete";
        write(mvc, removal, "{\"revision\":" + original.revision + "}").andExpect(status().isConflict());
        String latestRevision = "{\"revision\":" + updated.revision + "}";
        write(mvc, removal, latestRevision).andExpect(status().isOk());
        write(mvc, removal, latestRevision).andExpect(status().isNotFound());
        mvc.perform(get(path)).andExpect(content().json("[]"));
    }

    @Test
    void rentalListsKeepTheirOwnTasksAndRevisions() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        String path = "/api/sample-tasks";
        String landlord = path + "?list=LANDLORD";
        String tenant = path + "?list=TENANT";
        write(mvc, landlord, """
                {"title":"Inspect windows","intervalCount":1,"unitName":"years","notes":"Check the locks","notesFormat":"111110000000000"}
                """).andExpect(status().isOk());
        write(mvc, tenant, """
                {"title":"Replace filters","intervalCount":3,"unitName":"months","notes":"Check filter size"}
                """).andExpect(status().isOk());
        var task = samples.list(ReferenceList.LANDLORD).getFirst();
        mvc.perform(get(landlord)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].notesFormat").value("111110000000000"))
                .andExpect(jsonPath("$[0].unitName").value("years"));
        mvc.perform(get(tenant)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Replace filters"));
        mvc.perform(get(path)).andExpect(content().json("[]"));
        mvc.perform(get(path + "?list=UNKNOWN")).andExpect(status().isBadRequest());
        String update = """
                {"id":%d,"revision":%d,"title":"Check locks","intervalCount":2,"unitName":"years"}
                """.formatted(task.id, task.revision);
        write(mvc, path, update).andExpect(status().isNotFound());
        write(mvc, tenant, update).andExpect(status().isNotFound());
        String removal = path + "/" + task.id + "/delete?list=";
        write(mvc, removal + "TENANT", "{\"revision\":" + task.revision + "}").andExpect(status().isNotFound());
        write(mvc, landlord, update.replace("\"years\"", "\"unknown\"")).andExpect(status().isBadRequest());
        write(mvc, landlord, update).andExpect(status().isOk());
        mvc.perform(get(landlord)).andExpect(jsonPath("$[0].title").value("Check locks"));
        write(mvc, landlord, update).andExpect(status().isConflict());
        var updated = samples.list(ReferenceList.LANDLORD).getFirst();
        write(mvc, removal + "LANDLORD", "{\"revision\":" + updated.revision + "}").andExpect(status().isOk());
        mvc.perform(get(landlord)).andExpect(content().json("[]"));
        mvc.perform(get(tenant)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void migrationAddsAnEmptyListToAnExistingDatabase() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:sampleUpgrade;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        var config = Flyway.configure().dataSource(source)
                .placeholders(Map.of("largeText", "CLOB", "largeBinary", "BLOB"));
        config.target("8").load().migrate();
        var db = new JdbcTemplate(source);
        db.update("update house set name='Existing home', configured=true where id=1");
        db.update("""
                insert into chore(house_id,title,group_name,unit_name,timing,interval_count,due,archived,season_mask)
                values(1,'Existing maintenance','Exterior','months','fixed',1,current_date,false,0)
                """);

        config.target("9").load().migrate();

        assertEquals("Existing home", db.queryForObject("select name from house where id=1", String.class));
        assertEquals("Existing maintenance", db.queryForObject("select title from chore", String.class));
        assertEquals(0, db.queryForObject("select count(*) from sample_task", Integer.class));

        config.target("12").load().migrate();
        db.update("insert into sample_task(title,notes,notes_format) values('Existing','Text','1111')");
        config.target("13").load().migrate();
        assertEquals(1, db.queryForObject("""
                select count(*) from sample_task where title='Existing' and notes='Text' and notes_format='1111'
                and interval_count is null and unit_name is null
                """, Integer.class));
        config.target("14").load().migrate();
        assertEquals("SAMPLE", db.queryForObject("select task_list from sample_task where title='Existing'", String.class));
    }

    private ResultActions write(MockMvc mvc, String path, String body) throws Exception {
        return mvc.perform(post(path).header("X-HomeLense", "1").contentType("application/json").content(body));
    }
}
