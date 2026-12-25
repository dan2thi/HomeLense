package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import com.dan.homelense.service.HomeService;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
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
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:vehicles;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class VehicleTest {
    private static final String COVER = "data:image/jpeg;base64,/9j/4AAQSkZJRgAB/9k=";
    private static final String VEHICLE = """
        {"make":" Example ","model":"One","year":2025,"color":"Blue","licensePlate":"TEST 42",
         "zone":"America/Regina","details":"Winter tires","coverPhoto":"%s"}
        """.formatted(COVER);
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired HomeService homes;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
    }

    ResultActions save(String path, String json) throws Exception {
        return mvc.perform(post("/api/" + path).header("X-HomeLense","1")
                .contentType("application/json").content(json));
    }

    long create(String json) throws Exception {
        String response = save("vehicles", json).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return Long.parseLong(response.replaceAll("[^0-9]", ""));
    }

    String query(long id) {
        return "?houseId=" + id + "&rev=" + homes.state(id).home().revision;
    }

    @Test void profileRoundTripAndFailedEditsPreserveRevision() throws Exception {
        for (String invalid : new String[]{VEHICLE.replace("Example", ""), VEHICLE.replace("One", " "),
                VEHICLE.replace("2025","0"), VEHICLE.replace(COVER, "invalid")}) {
            save("vehicles", invalid).andExpect(status().isBadRequest());
        }
        long id = create(VEHICLE);
        var vehicle = homes.state(id).home();
        assertTrue(vehicle.vehicle);
        assertEquals("2025 Example One", vehicle.name);
        assertEquals(COVER, vehicle.coverPhoto);
        assertEquals("Winter tires", vehicle.details);
        assertEquals(Map.of("make","Example","model","One","year","2025","color","Blue","licensePlate","TEST 42"),
                vehicle.attributes);
        String q = query(id);
        save("vehicle" + q, VEHICLE.replace("2025", "2026").replace(COVER, "bad")).andExpect(status().isBadRequest());
        assertEquals("2025", homes.state(id).home().attributes.get("year"));
        save("home" + q, "{}").andExpect(status().isNotFound());
        save("vehicle" + q, VEHICLE.replace(COVER,"").replace("Blue","Gold")
                .replace("{","{\"nickname\":\"Daily\",")).andExpect(status().isOk());
        save("vehicle" + q, VEHICLE).andExpect(status().isConflict());
        mvc.perform(get("/api/state?houseId=" + id)).andExpect(jsonPath("$.home.vehicle").value(true))
                .andExpect(jsonPath("$.home.name").value("Daily"))
                .andExpect(jsonPath("$.home.attributes.color").value("Gold"))
                .andExpect(jsonPath("$.home.coverPhoto").doesNotExist());
    }

    @Test void vehicleTasksGroupsAndDocumentsStaySeparateFromHomesAndOtherVehicles() throws Exception {
        long id = create(VEHICLE);
        long other = create(VEHICLE.replace("One", "Two"));
        save("homes", """
            {"address":"Example St","yearBuilt":2002,"zone":"America/Regina"}
            """).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        mvc.perform(get("/api/homes")).andExpect(jsonPath("$[0].home.vehicle").value(false))
                .andExpect(jsonPath("$[1].home.vehicle").value(true));
        save("vehicle" + query(1), VEHICLE).andExpect(status().isNotFound());
        String q = query(id);
        save("appliance" + q, "{\"name\":\"Pump\",\"groupName\":\"Tools\"}").andExpect(status().isNotFound());
        save("paint-room" + q, "{\"name\":\"Room\"}").andExpect(status().isNotFound());
        mvc.perform(multipart("/api/record" + q).header("X-HomeLense","1").param("kind","Utilities"))
                .andExpect(status().isNotFound());
        String rename = """
                {"currentName":"Safety","newName":"Exterior"}
                """;
        save("home/group/rename" + q, rename).andExpect(status().isNotFound());
        save("task" + q, """
            {"title":"Check lights","groupName":"Safety","due":"2026-01-01","unitName":"months",
             "intervalCount":1,"timing":"floating"}
            """).andExpect(status().isOk());
        save("home/group/rename" + query(id), rename).andExpect(status().isOk());
        var snapshot = homes.state(id);
        assertTrue(snapshot.home().groupNames.isEmpty());
        var task = snapshot.tasks().getFirst();
        assertEquals("Exterior", task.groupName);
        String log = "/api/complete/" + task.id;
        mvc.perform(post(log + query(other)).header("X-HomeLense","1").param("done","2026-01-02"))
                .andExpect(status().isNotFound());
        mvc.perform(post(log + query(id)).header("X-HomeLense","1").param("done","2026-01-02"))
                .andExpect(status().isOk());
        byte[] contents = {1,2,3};
        mvc.perform(multipart("/api/record" + query(id))
                .file(new MockMultipartFile("file","registration.pdf","application/pdf",contents))
                .header("X-HomeLense","1").param("kind","Documents").param("title","Registration")
                .param("recorded","2026-01-01")).andExpect(status().isOk());
        long document = homes.state(id).records().getFirst().id;
        String file = "/api/record/" + document + "/file?houseId=";
        mvc.perform(get(file + id)).andExpect(content().bytes(contents));
        mvc.perform(get(file + other)).andExpect(status().isNotFound());
        mvc.perform(get(file + 1)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/homes/" + id + query(id)).header("X-HomeLense","1")).andExpect(status().isNoContent());
        for (String table : new String[]{"chore","service_entry","home_record","record_file"}) {
            assertEquals(0, db.queryForObject("select count(*) from " + table,Integer.class));
        }
        assertEquals(0, db.queryForObject("select count(*) from house_attributes where home_id=?",Integer.class,id));
        assertEquals("Example St", homes.state(1).home().address);
        assertEquals("Two", homes.state(other).home().attributes.get("model"));
    }

    @Test void upgradePreservesExistingHomesAndDefaultsToHome() {
        var source = new DriverManagerDataSource("jdbc:h2:mem:vehicleupgrade;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        var config = Flyway.configure().dataSource(source).placeholders(Map.of("largeText","CLOB","largeBinary","BLOB"));
        config.target("11").load().migrate();
        var jdbc = new JdbcTemplate(source);
        jdbc.update("update house set configured=true, name='Original', revision=9 where id=1");
        jdbc.update("insert into house_attributes values(1,'bedrooms','4')");
        config.target("12").load().migrate();
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from house where configured=true and vehicle=false and name='Original' and revision=9",Integer.class));
        assertEquals("4", jdbc.queryForObject("select setting_text from house_attributes where home_id=1",String.class));
    }
}
