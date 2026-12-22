package com.dan.homelense.service.utility;
import com.dan.homelense.dto.UtilityBillInput;
import java.math.BigDecimal;
import static com.dan.homelense.service.utility.BillText.*;

public final class SaskPowerBillParser implements BillParser {
    public boolean supports(String text) { return contains(text,"SaskPower") && contains(text,"Electricity billed for"); }
    public UtilityBillInput parse(String raw) {
        String text = normalize(raw);
        var p = period(text);
        var usage = number(match(text,"Electricity billed for[ \\t]+\\d+[ \\t]+days[ \\t.]+("+NUMBER+")[ \\t]*kWh","electricity usage").group(1));
        // Sum current electrical charges and tax; the amount due can include a prior balance.
        BigDecimal total = charge(text,"Total electrical charges").add(charge(text,"Total surcharge and taxes"));
        // New Charges is an independent cross-check when present.
        if (contains(text,"New Charges:")) {
            var m = match(text,"New Charges:[ \\t]*("+MONEY+")","new charges");
            if (total.compareTo(number(m.group(1))) != 0) throw new IllegalArgumentException("Electricity charge totals disagree. Review or enter manually.");
        }
        return new UtilityBillInput(null,"ELECTRICITY",p[0],p[1],usage,"kWh",total,null,null,null);
    }
}
