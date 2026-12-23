package com.dan.homelense;

import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GroupMigrationTest {
    @Test void upgradePreservesGroupLabelsAndExactHomeSizeText() {
        var source = new DriverManagerDataSource("jdbc:h2:mem:upgrade;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        var config = Flyway.configure().dataSource(source).placeholders(Map.of("largeText", "CLOB", "largeBinary", "BLOB"));
        config.target("7").load().migrate();
        var db = new JdbcTemplate(source);
        db.update("insert into house_attributes values(1,'sizeM2','244.60'),(1,'bedrooms','3')");
        db.update("insert into home_area_names values(1,'Exterior','Yard')");
        db.update("insert into appliance(house_id,name,area,retired) values(1,'Pump','Yard',false)");
        db.update("""
                insert into chore(house_id,appliance_id,title,area,unit_name,timing,interval_count,due,archived)
                values(1,1,'Clean','Yard','months','fixed',1,current_date,false)
                """);
        db.update("""
                insert into service_entry(house_id,task_id,title,area,done,previous_due)
                values(1,1,'Clean','Original label',current_date,current_date)
                """);
        config.target("8").load().migrate();
        assertEquals("244.60", db.queryForObject("select setting_text from house_attributes where setting_name='sizeSqFt'", String.class));
        assertEquals("3", db.queryForObject("select setting_text from house_attributes where setting_name='bedrooms'", String.class));
        assertEquals("Yard", db.queryForObject("select display_name from home_group_names where original_name='Exterior'", String.class));
        assertEquals("Yard", db.queryForObject("select group_name from appliance", String.class));
        assertEquals("Yard", db.queryForObject("select group_name from chore", String.class));
        assertEquals("Original label", db.queryForObject("select group_name from service_entry", String.class));
    }
}
