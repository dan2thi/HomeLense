package com.dan.homelense.service.utility;
import com.dan.homelense.dto.UtilityBillInput;

public interface BillParser {
    boolean supports(String text);
    UtilityBillInput parse(String text);
}
