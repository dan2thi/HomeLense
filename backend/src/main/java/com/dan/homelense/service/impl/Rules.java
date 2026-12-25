package com.dan.homelense.service.impl;

import com.dan.homelense.dto.Upload;
import com.dan.homelense.entity.Chore;
import com.dan.homelense.entity.House;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class Rules {
    private Rules() {}

    static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found.");
    }

    static String extension(Upload upload) {
        return switch (upload.mediaType()) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "application/pdf" -> ".pdf";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attach a PDF, JPG or PNG.");
        };
    }

    static LocalDate today(House house) {
        return LocalDate.now(ZoneId.of(house.zone));
    }

    static void check(boolean condition,String reason) {
        if(!condition) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,reason);
    }
    static String field(String text,int len,boolean required) {
        String t=text==null?"":text.strip();
        check(t.length()<=len && (!required || !t.isBlank()),"Check required fields and text length.");
        return t;
    }
    static String name(String text) { return field(text,120,true); }
    static String notes(String text) { return field(text,1500,false); }
    static void frequency(Integer intervalCount, String unitName) {
        check(intervalCount != null && intervalCount >= 1 && intervalCount <= 3650, "Check the repeat interval.");
        check(Chore.supports(unitName), "Choose a repeat unit.");
    }
    static LocalDate valid(LocalDate date) {
        check(date!=null && date.getYear()>=1900 && date.getYear()<=2500,"Enter a valid date from 1900 to 2500.");
        return date;
    }

    static BigDecimal amount(BigDecimal n) {
        check(n==null || (n.scale()<=2 && n.signum()>=0 && n.compareTo(new BigDecimal("99999999"))<=0),"Check the amount.");
        return n;
    }
    static Integer duration(Integer n) {
        check(n==null || (n>=0 && n<=525600),"Enter minutes as a positive whole number.");
        return n;
    }
}
