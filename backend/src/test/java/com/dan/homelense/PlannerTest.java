package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import com.dan.homelense.service.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.dto.*;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.mock.web.MockMultipartFile;

@ActiveProfiles("h2")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:testdb;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
class PlannerTest {
    @Autowired HomeService homes;
    @Autowired TaskService tasks;
    Chore chore(String unit,String mode) {
        var c=new Chore(); c.title="Filter"; c.groupName="Basement"; c.intervalCount=1;
        c.unitName=unit; c.timing=mode; c.due=LocalDate.parse("2024-01-31");
        return c;
    }
    @Test void calendar() {
        var c=chore("months","fixed");
        assertEquals(LocalDate.parse("2024-02-29"),c.after(c.due));
        assertEquals(LocalDate.parse("2024-04-30"),c.after(LocalDate.parse("2024-04-10")));
        c.timing="floating";
        assertEquals(LocalDate.parse("2024-05-10"),c.after(LocalDate.parse("2024-04-10")));
    }
    @Test void once() { var c=chore("once","fixed"); assertNull(c.after(c.due)); }
    @Test void seasonalCalendar() {
        var c = chore("months", "floating");
        c.seasonMask = 224; // June, July and August
        assertEquals(LocalDate.parse("2027-06-15"), c.after(LocalDate.parse("2026-08-15")));
        assertEquals(LocalDate.parse("2026-08-15"), c.after(LocalDate.parse("2026-07-15")));
        c.timing = "fixed";
        c.due = LocalDate.parse("2026-08-10");
        assertEquals(LocalDate.parse("2027-06-10"), c.after(LocalDate.parse("2026-08-15")));
        c.seasonMask = 2;
        assertEquals(LocalDate.parse("2028-02-29"), c.rollForward(LocalDate.parse("2027-12-31")));
        c.seasonMask = 4;
        assertEquals(LocalDate.parse("2028-03-31"), c.rollForward(LocalDate.parse("2027-12-31")));
    }
    @Test void weekly() {
        var c=chore("weeks","floating"); c.intervalCount=2;
        assertEquals(c.due.plusDays(14),c.after(c.due));
    }
    @Test void saveCompleteUndo() throws Exception {
        TaskRequest c = new TaskRequest(null, "Filter", "Basement", LocalDate.parse("2024-01-31"),
                "months", 1, "floating", null, null, null, null, false, null);
        tasks.save(1,0,c);
        var task=homes.state(1).tasks().getFirst();
        assertThrows(ResponseStatusException.class,()->tasks.save(1,0,c));
        assertThrows(ResponseStatusException.class,()->tasks.complete(1,1,task.id,new Completion(LocalDate.now().plusDays(5),"","",null,null),null));
        var f=new MockMultipartFile("file","test.pdf","application/pdf","sample".getBytes());
        tasks.complete(1,1,task.id,new Completion(task.due,"Test","Changed",BigDecimal.TEN,15),new Upload(f.getContentType(),f.getBytes()));
        var state=homes.state(1);
        assertEquals(LocalDate.parse("2024-02-29"),(state.tasks().getFirst()).due);
        var e=state.entries().getFirst();
        assertArrayEquals(f.getBytes(),tasks.file(1,e.id).content());
        tasks.undo(1,2,e.id);
        assertEquals(task.due,(homes.state(1).tasks().getFirst()).due);
        assertTrue(homes.state(1).entries().isEmpty());
        assertThrows(ResponseStatusException.class,()->tasks.file(1,e.id));
    }
}

