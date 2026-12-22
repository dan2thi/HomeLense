package com.dan.homelense.service.utility;
import com.dan.homelense.dto.UtilityBillInput;
import static com.dan.homelense.service.utility.BillText.*;

public final class SaskatoonWaterBillParser implements BillParser {
    public boolean supports(String text) { return contains(text,"WATER, SEWER & INFRASTRUCTURE") && contains(text,"Saskatoon"); }
    public UtilityBillInput parse(String raw) {
        String text = normalize(raw);
        // Only this section describes the water/sewer/infrastructure charges; waste services have separate dates.
        int start = text.toUpperCase(java.util.Locale.ROOT).indexOf("WATER, SEWER & INFRASTRUCTURE");
        String section = text.substring(start).split("(?i)STORM WATER MANAGEMENT CHARGE|RECYCLING, ORGANICS",2)[0];
        var p = period(section);
        var u = match(section,"("+NUMBER+")[ \\t]*(ft(?:³|3)|m(?:³|3))(?=\\s|$)","water consumption");
        String unit = u.group(2).toLowerCase(java.util.Locale.ROOT).startsWith("ft") ? "ft3" : "m3";
        var water = charge(section,"Water").add(charge(section,"Water Service Charge for[ \\t]+\\d+[ \\t]+days"));
        var sewer = charge(section,"Sewer").add(charge(section,"Sewer Service Charge for[ \\t]+\\d+[ \\t]+days"));
        var infrastructure = charge(section,"Infrastructure");
        return new UtilityBillInput(null,"WATER",p[0],p[1],number(u.group(1)),unit,null,water,sewer,infrastructure);
    }
}
