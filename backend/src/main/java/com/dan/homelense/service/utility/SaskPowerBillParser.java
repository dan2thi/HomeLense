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
        // Some bills list federal carbon tax (including its GST) as a separate subtotal.
        BigDecimal total = charge(text,"Total electrical charges").add(charge(text,"Total surcharge and taxes"));
        if (contains(text,"Total federal carbon tax"))
            total = total.add(charge(text,"Total federal carbon tax"));
        // Compare signed amounts. Amount Due can include a prior balance.
        if (contains(text,"New Charges:")) {
            var summary = signedAmount(text,"New Charges:[ \\t]*",NUMBER,"new charges");
            if (total.compareTo(summary) != 0)
                throw new IllegalArgumentException("Electricity charge totals disagree. Review or enter manually.");
        }
        return new UtilityBillInput(null,"ELECTRICITY",p[0],p[1],usage,"kWh",total,null,null,null);
    }
}
