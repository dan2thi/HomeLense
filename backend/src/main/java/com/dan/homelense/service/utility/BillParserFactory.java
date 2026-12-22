package com.dan.homelense.service.utility;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class BillParserFactory {
    private final List<BillParser> parsers = List.of(new SaskPowerBillParser(), new SaskEnergyBillParser(), new SaskatoonWaterBillParser());
    public BillParser select(String text) {
        var matches = parsers.stream().filter(p -> p.supports(text)).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Unknown or ambiguous bill format. Enter the bill manually.");
        return matches.getFirst();
    }
}
