package com.dan.homelense;

import com.dan.homelense.config.Ingress;
import com.dan.homelense.dto.Profile;
import com.dan.homelense.service.HomeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:recordattachments;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class RecordAttachmentTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired HomeService homes;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;

    @Test void appendFilesKeepLegacyDownloadAndEnforceOwnershipAndTotalLimit() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        var home = new Profile(null, "America/Regina", "", "Test address", "House", 2020, null, null);
        long house = homes.add(home);
        long other = homes.add(home);
        mvc.perform(record(house, null)
                .file(new MockMultipartFile("file", "legacy.pdf", "application/pdf", new byte[]{1})))
                .andExpect(status().isOk());
        var saved = homes.state(house).records().getFirst();
        var update = record(house, saved.id);
        update.file(attachment("receipt.pdf", "application/pdf", 2))
                .file(attachment("photo.png", "image/png", 3));
        mvc.perform(update).andExpect(status().isOk());
        saved = homes.state(house).records().getFirst();
        var files = saved.attachments;
        assertEquals(2, files.size());
        assertEquals("receipt.pdf", files.getFirst().fileName());
        assertEquals("photo.png", files.getLast().fileName());
        String legacy = "/api/record/" + saved.id + "/file";
        String link = legacy + "/" + files.getFirst().id();
        mvc.perform(get(legacy).param("houseId", Long.toString(house))).andExpect(content().bytes(new byte[]{1}));
        mvc.perform(get(link).param("houseId", Long.toString(house))).andExpect(content().bytes(new byte[]{2}));
        mvc.perform(get(link).param("houseId", Long.toString(other))).andExpect(status().isNotFound());
        mvc.perform(record(house, null).file(attachment("manual.pdf", "application/pdf", 4))).andExpect(status().isOk());
        long second = homes.state(house).records().stream().filter(r -> !r.id.equals(files.getFirst().recordId())).findFirst().orElseThrow().id;
        mvc.perform(get("/api/record/" + second + "/file/" + files.getFirst().id())
                .param("houseId", Long.toString(house))).andExpect(status().isNotFound());

        long revision = homes.state(house).home().revision;
        mvc.perform(record(house, saved.id).file(attachment("invalid.txt", "text/plain", 5)))
                .andExpect(status().isBadRequest());
        var overLimit = record(house, saved.id);
        for (int i = 0; i < 8; i++) overLimit.file(attachment("extra-" + i + ".pdf", "application/pdf", i));
        mvc.perform(overLimit).andExpect(status().isBadRequest());
        assertEquals(revision, homes.state(house).home().revision);
        assertEquals(3L, db.queryForObject("select count(*) from record_attachment", Long.class));
        var stale = record(house, saved.id).file(attachment("late.pdf", "application/pdf", 6));
        mvc.perform(record(house, saved.id).file(attachment("more.pdf", "application/pdf", 7)))
                .andExpect(status().isOk());
        mvc.perform(stale).andExpect(status().isConflict());

        homes.delete(house, homes.state(house).home().revision);
        assertEquals(0L, db.queryForObject("select count(*) from record_attachment", Long.class));
        assertEquals(0L, db.queryForObject("select count(*) from record_file", Long.class));
        assertTrue(homes.state(other).records().isEmpty());
    }

    private MockMultipartHttpServletRequestBuilder record(long houseId, Long id) {
        var request = multipart("/api/record").header("X-HomeLense", "1")
                .param("houseId", Long.toString(houseId))
                .param("rev", Long.toString(homes.state(houseId).home().revision))
                .param("title", "Test record").param("kind", "Documents").param("recorded", "2026-01-01");
        if (id != null) request.param("id", id.toString());
        return request;
    }

    private MockMultipartFile attachment(String name, String type, int value) {
        return new MockMultipartFile("attachments", name, type, new byte[]{(byte) value});
    }
}
