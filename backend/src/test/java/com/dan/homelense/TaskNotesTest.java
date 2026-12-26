package com.dan.homelense;

import com.dan.homelense.entity.ReferenceList;

import com.dan.homelense.dto.ApplianceRequest;
import com.dan.homelense.dto.SampleTaskRequest;
import com.dan.homelense.dto.TaskRequest;
import com.dan.homelense.service.ApplianceService;
import com.dan.homelense.service.SampleTaskService;
import com.dan.homelense.service.HomeService;
import com.dan.homelense.service.TaskService;
import java.time.LocalDate;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("h2")
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:tasknotes;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class TaskNotesTest {
    @Autowired HomeService homes;
    @Autowired TaskService tasks;
    @Autowired ApplianceService appliances;
    @Autowired SampleTaskService samples;

    @Test void sharesListAndLinkFormattingAcrossNoteTypes() {
        String text = "Manual\n" + "x".repeat(1600);
        String style = """
                {"lists":"bn","links":[{"from":0,"to":6,"href":"https://example.org/manual"}]}
                """.strip();
        samples.save(ReferenceList.SAMPLE, new SampleTaskRequest(null, null, "Inspect", text, style, null, null));
        var sample = samples.list(ReferenceList.SAMPLE).getFirst();
        assertEquals(style, sample.notesFormat);
        assertEquals(text, sample.notes);
        var device = new ApplianceRequest(null, "Pump", "Exterior", null, null, null, null, text, style, false);
        appliances.save(1, homes.state(1).home().revision, device);
        var saved = homes.state(1).appliances().getFirst();
        assertEquals(style, saved.notesFormat);
        assertEquals(text, saved.notes);
        long revision = homes.state(1).home().revision;
        for (String invalid : new String[]{style.replace("https:", "javascript:"), style.replace("bn", "x"),
                style.replace("\"to\":6", "\"to\":2000"), "{broken"}) {
            assertThrows(ResponseStatusException.class, () -> samples.save(ReferenceList.SAMPLE,
                    new SampleTaskRequest(sample.id, sample.revision, "Inspect", text, invalid, null, null)));
            assertThrows(ResponseStatusException.class, () -> appliances.save(1, revision,
                    new ApplianceRequest(saved.id, "Pump", "Exterior", null, null, null, null, text, invalid, false)));
        }
        assertEquals(revision, homes.state(1).home().revision);
        assertEquals(style, samples.list(ReferenceList.SAMPLE).getFirst().notesFormat);
        samples.save(ReferenceList.SAMPLE, new SampleTaskRequest(sample.id, sample.revision, "Inspect", "Plain", null, null, null));
        assertNull(samples.list(ReferenceList.SAMPLE).getFirst().notesFormat);
    }

    @Test void formattedNotesRoundTripAndRejectInvalidUpdates() {
        var input = new TaskRequest(null, "Check fence", "Exterior", LocalDate.parse("2027-05-01"),
                "once", 1, "fixed", null, "DIY", "Check\n" + "x".repeat(9994), "777770" + "0".repeat(9994),
                false, null);
        long revision = homes.state(1).home().revision;
        tasks.save(1, revision, input);
        var snapshot = homes.state(1);
        var saved = snapshot.tasks().getFirst();
        assertEquals(input.notes(), saved.notes);
        assertEquals(input.notesFormat(), saved.notesFormat);
        long current = snapshot.home().revision;
        for (String invalid : new String[]{"77", "9", "x"}) {
            var update = new TaskRequest(saved.id, "Fence", "Exterior", input.due(),
                    "once", 1, "fixed", null, "DIY", "a", invalid, false, null);
            assertThrows(ResponseStatusException.class, () -> tasks.save(1, current, update));
        }
        var tooLong = new TaskRequest(saved.id, "Fence", "Exterior", input.due(),
                "once", 1, "fixed", null, "DIY", "x".repeat(10001), null, false, null);
        assertThrows(ResponseStatusException.class, () -> tasks.save(1, current, tooLong));
        assertEquals(current, homes.state(1).home().revision);
    }

    @Test void upgradeRemovesEstimatesAndPreservesNotesAndLoggedWork() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:notesUpgrade;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        var config = Flyway.configure().dataSource(source)
                .placeholders(Map.of("largeText", "CLOB", "largeBinary", "BLOB"));
        config.target("9").load().migrate();
        var db = new JdbcTemplate(source);
        String text = "Before\n  <b>Check</b> & inspect";
        db.update("""
                insert into chore(house_id,title,group_name,unit_name,timing,interval_count,due,archived,budget,estimate,notes)
                values(1,'Fence','Exterior','months','fixed',1,current_date,false,119.75,45,?)
                """, text);
        db.update("""
                insert into service_entry(house_id,task_id,title,group_name,done,previous_due,cost,minutes)
                values(1,1,'Fence','Exterior',current_date,current_date,135.25,60)
                """);
        config.target("10").load().migrate();
        db.update("insert into sample_task(title,notes) values('Inspect',?)", text);
        db.update("insert into appliance(house_id,name,group_name,notes,retired) values(1,'Pump','Exterior',?,false)", text);
        config.target("11").load().migrate();

        assertEquals(text, db.queryForObject("select notes from chore", String.class));
        assertEquals(text, db.queryForObject("select notes from sample_task", String.class));
        assertEquals(text, db.queryForObject("select notes from appliance", String.class));
        assertNull(db.queryForObject("select notes_format from appliance", String.class));
        assertNull(db.queryForObject("select notes_format from sample_task", String.class));
        assertNull(db.queryForObject("select notes_format from chore", String.class));
        assertEquals(0, db.queryForObject("""
                select count(*) from information_schema.columns
                where table_name='chore' and column_name in ('budget','estimate')
                """, Integer.class));
        assertEquals(1, db.queryForObject("select count(*) from service_entry where cost=135.25 and minutes=60", Integer.class));
    }
}
