package com.dan.homelense;

import com.dan.homelense.dto.Upload;
import com.dan.homelense.service.utility.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class UtilityParserTest {
    static byte[] pdf(String text) throws Exception {
        try(var doc=new PDDocument();var out=new ByteArrayOutputStream()) {
            var page=new PDPage();doc.addPage(page);
            try(var stream=new PDPageContentStream(doc,page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),10);
                stream.setLeading(15);
                stream.newLineAtOffset(30,750);
                for(String line:text.split("\n")) {stream.showText(line);stream.newLine();}
                stream.endText();
            }
            doc.save(out);return out.toByteArray();
        }
    }
    static String power(String start,String end,String usage,String electrical,String taxes,String total) {
        return """
            SASKPOWER ACCOUNT NUMBER: 0000
            BILLING PERIOD: %s - %s
            AMOUNT DUE $999.99
            Electricity billed for 32 days ....................... %s kWh
            Cost of electricity: 100 kWh x $0.15476/kWh 15.48
            Total electrical charges ............................. %s
            Total surcharge and taxes ............................ %s
            New Charges: $%s
            Amount Due: $999.99
            """.formatted(start,end,usage,electrical,taxes,total);
    }
    static String gas(String end,String start,String usage) {
        return """
            %s  %s
            BILL ISSUED DEC 07, 2026
            GAS DELIVERY SERVICE (0000)
            Delivery Charge %s M³ X $0.1113 /M³ 25.47
            GAS SUPPLY COST
            Gas Supplied by SaskEnergy
            Gas Consumption Charge %s M³ X $0.1264 /M³ 28.92
            EQUALIZED PAYMENT PLAN
            Current Installment 90.00
            """.formatted(end,start,usage,usage);
    }
    static String water(String start,String end,String usage,String water,String waterService,String sewer,String sewerService,String infra) {
        return """
            City of Saskatoon
            WATER, SEWER & INFRASTRUCTURE Billing Period %s - %s
            Current Billing Read Previous Billed Read Multiplier Usage
            Actual 1500.111 Actual 1450.222 35.315 %s ft3
            Water $%s
            Water Service Charge for 29 days $%s
            Sewer $%s
            Sewer Service Charge for 29 days $%s
            Infrastructure $%s
            STORM WATER MANAGEMENT CHARGE $9.07
            RECYCLING, ORGANICS & GARBAGE Billing Period Aug 23, 2026 - Sep 23, 2026
            Total Current Services $999.99
            """.formatted(start,end,usage,water,waterService,sewer,sewerService,infra);
    }
    private static void decimal(String expected,BigDecimal actual) {assertEquals(0,new BigDecimal(expected).compareTo(actual));}
    private static com.dan.homelense.dto.UtilityBillInput parse(String text) throws Exception {
        String extracted=new PdfBillReader().text(new Upload("application/pdf",pdf(text)));
        return new BillParserFactory().select(extracted).parse(extracted);
    }
    @Test void electricityThreePeriods() throws Exception {
        var p=parse(power("Feb. 9, 2026","March 13, 2026","488","106.68","16.00","122.68"));
        assertEquals(LocalDate.parse("2026-02-09"),p.periodStart());decimal("488",p.usage());decimal("122.68",p.electricityCost());
        p=parse(power("July 13, 2026","Aug. 17, 2026","991","184.53","27.68","212.21"));
        decimal("991",p.usage());decimal("212.21",p.electricityCost());
        p=parse(power("Nov. 10, 2026","Dec. 16, 2026","792","153.73","23.06","176.79"));
        decimal("792",p.usage());decimal("176.79",p.electricityCost());
    }
    @Test void electricityCreditsUseTheSignOfNewCharges() throws Exception {
        String credit=power("Mar. 1, 2025","Apr. 2, 2025","1,250","40.00CR","6.00 CR","46.00 CR");
        decimal("-46.00",parse(credit).electricityCost());
        decimal("-46.00",parse(credit.replace(": $46.00 CR",":$46CR")).electricityCost());
        assertThrows(IllegalArgumentException.class,()->parse(credit.replace("$46.00 CR","$46.00")));
    }
    @Test void electricityIncludesSeparateFederalCarbonTaxOnce() throws Exception {
        String bill=power("Jan. 1, 2025","Feb. 2, 2025","650","100.00","15.00","119.20")
                .replace("Total surcharge","Federal Carbon Charge 4.00\nGST 0.20\nTotal federal carbon tax .... 4.20\nTotal surcharge");
        decimal("119.20",parse(bill).electricityCost());
        assertThrows(IllegalArgumentException.class,()->parse(bill.replace("119.20","115.00")));
    }
    @Test void electricityCreditIncludesFederalCarbonTaxCredit() throws Exception {
        String bill=power("Dec. 1, 2024","Jan. 2, 2025","1,250","40.00CR","6.00CR","48.10 CR")
                .replace("Total surcharge","Total federal carbon tax .... 2.10CR\nTotal surcharge");
        var result=parse(bill);
        decimal("1250",result.usage());
        decimal("-48.10",result.electricityCost());
        assertThrows(IllegalArgumentException.class,()->parse(bill.replace("48.10","48.11")));
    }
    @Test void gasThreePeriods() throws Exception {
        for(var v:new String[][]{{"MAY 04, 2026","APR 02, 2026","231.559"},{"SEP 02, 2026","AUG 05, 2026","49.036"},{"DEC 02, 2026","NOV 03, 2026","228.835"}}) {
            var p=parse(gas(v[0],v[1],v[2]));decimal(v[2],p.usage());assertTrue(p.periodStart().isBefore(p.periodEnd()));
            assertNull(p.electricityCost());assertNull(p.waterCost());assertEquals("m3",p.unit());
        }
    }
    @Test void waterThreePeriodsAndCostBreakdown() throws Exception {
        var p=parse(water("Jan 23, 2026","Feb 23, 2026","577.79","37.24","21.89","14.23","21.89","26.32"));
        decimal("577.79",p.usage());decimal("59.13",p.waterCost());decimal("36.12",p.sewerCost());decimal("26.32",p.infrastructureCost());
        p=parse(water("Apr 23, 2026","May 23, 2026","1,577.20","118.76","21.18","45.38","21.18","71.84"));
        decimal("1577.20",p.usage());decimal("139.94",p.waterCost());decimal("66.56",p.sewerCost());decimal("71.84",p.infrastructureCost());
        p=parse(water("Aug 23, 2026","Sep 21, 2026","1,590.87","121.12","20.48","46.28","20.48","72.46"));
        assertEquals(LocalDate.parse("2026-09-21"),p.periodEnd());decimal("1590.87",p.usage());
        decimal("141.60",p.waterCost());decimal("66.76",p.sewerCost());decimal("72.46",p.infrastructureCost());assertEquals("ft3",p.unit());
        p=parse(water("Aug 23, 2026","Sep 21, 2026","1,590.87","121.12 Credit Card","20.48","46.28","20.48","72.46 CR"));
        decimal("141.60",p.waterCost());decimal("-72.46",p.infrastructureCost());
    }
    @Test void rejectsUnknownAndInconsistent() throws Exception {
        assertThrows(IllegalArgumentException.class,()->parse("Unrecognized provider"));
        assertThrows(IllegalArgumentException.class,()->parse(power("Nov. 10, 2026","Dec. 16, 2026","792","153.73","23.06","100.00")));
        assertThrows(IllegalArgumentException.class,()->new PdfBillReader().text(new Upload("application/pdf",new byte[]{1,2,3})));
    }
}
