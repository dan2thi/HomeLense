package com.dan.homelense;
import com.dan.homelense.config.Ingress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("h2")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:utilities;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class UtilityBillTest {
    @Autowired WebApplicationContext context;
    @Autowired Ingress ingress;
    @Autowired JdbcTemplate db;
    private String query(long house) {
        return "?houseId="+house+"&rev="+db.queryForObject("select revision from house where id=?",Long.class,house);
    }
    @Test void reviewSaveEditAndDelete() throws Exception {
        MockMvc mvc=MockMvcBuilders.webAppContextSetup(context).addFilters(ingress).build();
        for(int i=1;i<=2;i++) mvc.perform(post("/api/homes").header("X-HomeLense","1").contentType("application/json")
                .content("{\"address\":\"Example "+i+"\",\"yearBuilt\":2000,\"zone\":\"America/Regina\"}"))
                .andExpect(status().isOk());
        byte[] pdf=UtilityParserTest.pdf(UtilityParserTest.power("Nov. 10, 2026","Dec. 16, 2026","792","153.73","23.06","176.79"));
        var file=new MockMultipartFile("file","electricity.pdf","application/pdf",pdf);
        mvc.perform(multipart("/api/utility/preview?houseId=1").file(file).header("X-HomeLense","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.kind").value("ELECTRICITY")).andExpect(jsonPath("$.usage").value(792))
                .andExpect(jsonPath("$.electricityCost").value(176.79));
        assertEquals(0,db.queryForObject("select count(*) from utility_bill",Integer.class));
        mvc.perform(multipart("/api/utility"+query(1)).file(file).header("X-HomeLense","1").param("kind","ELECTRICITY")
                .param("periodStart","2026-11-10").param("periodEnd","2026-12-16").param("usage","792")
                .param("unit","kWh").param("electricityCost","176.79")).andExpect(status().isOk());
        long id=db.queryForObject("select id from utility_bill",Long.class);
        mvc.perform(get("/api/state?houseId=1")).andExpect(jsonPath("$.utilityBills[0].fileName").value("electricity.pdf"))
                .andExpect(jsonPath("$.utilityBills[0].electricityCost").value(176.79))
                .andExpect(jsonPath("$.utilityBills[0].content").doesNotExist());
        mvc.perform(get("/api/utility/"+id+"/file?houseId=1")).andExpect(status().isOk()).andExpect(content().bytes(pdf));
        mvc.perform(get("/api/utility/"+id+"/file?houseId=2")).andExpect(status().isNotFound());
        mvc.perform(multipart("/api/utility"+query(1)).file(file).header("X-HomeLense","1").param("kind","ELECTRICITY")
                .param("periodStart","2026-01-01").param("periodEnd","2026-02-01").param("usage","50")
                .param("unit","kWh").param("electricityCost","30")).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/utility"+query(1)).header("X-HomeLense","1").param("kind","ELECTRICITY")
                .param("periodStart","2026-11-10").param("periodEnd","2026-12-16").param("usage","50")
                .param("unit","kWh").param("electricityCost","30")).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/utility"+query(1)).header("X-HomeLense","1").param("id",""+id).param("kind","ELECTRICITY")
                .param("periodStart","2026-11-10").param("periodEnd","2026-12-16").param("usage","793")
                .param("unit","kWh").param("electricityCost","176.79")).andExpect(status().isOk());
        mvc.perform(multipart("/api/utility"+query(2)).header("X-HomeLense","1").param("kind","GAS")
                .param("periodStart","2026-11-03").param("periodEnd","2026-12-02").param("usage","228.835")
                .param("unit","m3")).andExpect(status().isOk());
        mvc.perform(get("/api/state?houseId=2")).andExpect(jsonPath("$.utilityBills.length()").value(1))
                .andExpect(jsonPath("$.utilityBills[0].kind").value("GAS"));
        mvc.perform(multipart("/api/utility"+query(1)).header("X-HomeLense","1").param("kind","WATER")
                .param("periodStart","2026-01-01").param("periodEnd","2026-02-01").param("usage","12.3")
                .param("unit","m3").param("waterCost","20.1").param("sewerCost","30.50").param("infrastructureCost","10")).andExpect(status().isOk());
        var waterId=db.queryForObject("select id from utility_bill where kind='WATER'",Long.class);
        mvc.perform(post("/api/utility/"+waterId+"/delete"+query(1)).header("X-HomeLense","1")).andExpect(status().isOk());
        mvc.perform(delete("/api/homes/1"+query(1)).header("X-HomeLense","1")).andExpect(status().isNoContent());
        assertEquals(0,db.queryForObject("select count(*) from utility_bill_file",Integer.class));
        assertEquals(1,db.queryForObject("select count(*) from utility_bill",Integer.class));
    }
}
