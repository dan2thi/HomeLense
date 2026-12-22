package com.dan.homelense.service.utility;
import com.dan.homelense.dto.UtilityBillInput;
import static com.dan.homelense.service.utility.BillText.*;

public final class SaskEnergyBillParser implements BillParser {
    public boolean supports(String text) { return contains(text,"SaskEnergy") && contains(text,"Gas Delivery Service"); }
    public UtilityBillInput parse(String raw) {
        String text = normalize(raw);
        // The meter date line prints the current reading date first and the previous date second.
        var dates = match(text,"("+DATE+")[ \\t]+("+DATE+")","gas meter reading dates");
        var usage = number(match(text,"Delivery Charge[ \\t]+("+NUMBER+")[ \\t]*M(?:³|3)[ \\t]*X","gas usage").group(1));
        var supply = number(match(text,"Gas Consumption Charge[ \\t]+("+NUMBER+")[ \\t]*M(?:³|3)[ \\t]*X","gas consumption").group(1));
        if (usage.compareTo(supply) != 0) throw new IllegalArgumentException("Gas usage values disagree. Review or enter manually.");
        return new UtilityBillInput(null,"GAS",date(dates.group(2)),date(dates.group(1)),usage,"m3",null,null,null,null);
    }
}
