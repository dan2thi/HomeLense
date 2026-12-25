package com.dan.homelense.service.impl;
import com.dan.homelense.dto.*;
import com.dan.homelense.entity.*;
import com.dan.homelense.repository.*;
import com.dan.homelense.service.UtilityBillService;
import com.dan.homelense.service.utility.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Set;
import static com.dan.homelense.service.impl.Rules.*;

@Service
@Transactional
public class UtilityBillServiceImpl implements UtilityBillService {
    private final HouseAccess access;
    private final HouseRepository houses;
    private final UtilityBillRepository bills;
    private final UtilityBillFileRepository files;
    private final PdfBillReader reader;
    private final BillParserFactory factory;

    public UtilityBillServiceImpl(HouseAccess access, HouseRepository houses, UtilityBillRepository bills,
             UtilityBillFileRepository files, PdfBillReader reader, BillParserFactory factory) {
        this.access=access; this.houses=houses; this.bills=bills; this.files=files; this.reader=reader; this.factory=factory;
    }
    @Override @Transactional(readOnly=true)
    public UtilityBillInput preview(long houseId, Upload upload) {
        houses.findById(houseId).filter(h -> h.configured && !h.vehicle).orElseThrow(Rules::missing);
        try {
            var text = reader.text(upload);
            var result = factory.select(text).parse(text);
            validate(result);
            return result;
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IOException | java.time.DateTimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot read this PDF bill. Enter the details manually.");
        }
    }
    private static void validate(UtilityBillInput input) {
        check(input.kind() != null && Set.of("ELECTRICITY","GAS","WATER").contains(input.kind()), "Choose a utility type.");
        valid(input.periodStart()); valid(input.periodEnd());
        check(input.periodStart().isBefore(input.periodEnd()), "The period end must follow the start.");
        check(input.usage()!=null && input.usage().signum()>=0 && input.usage().scale()<=4 &&
                    input.usage().precision()-input.usage().scale()<=12, "Enter valid usage (up to four decimal places).");
        switch(input.kind()) {
            case "ELECTRICITY" -> {
                check("kWh".equals(input.unit()), "Enter electricity in kWh.");
                requiredCost(input.electricityCost());
                check(input.waterCost()==null && input.sewerCost()==null && input.infrastructureCost()==null, "Unexpected water charges.");
            }
            case "GAS" -> {
                check("m3".equals(input.unit()), "Enter gas in cubic metres.");
                check(input.electricityCost()==null && input.waterCost()==null && input.sewerCost()==null && input.infrastructureCost()==null, "Gas tracks usage only.");
            }
            case "WATER" -> {
                check("ft3".equals(input.unit()) || "m3".equals(input.unit()), "Enter water in cubic feet or cubic metres.");
                requiredCost(input.waterCost()); requiredCost(input.sewerCost()); requiredCost(input.infrastructureCost());
                check(input.electricityCost()==null, "Unexpected electricity charge.");
            }
        }
    }
    private static void requiredCost(BigDecimal cost) {
        // Net service charges may be negative when corrected or credited.
        check(cost != null && cost.scale() <= 2 && cost.abs().compareTo(new BigDecimal("99999999.99"))<=0, "Enter valid service charges.");
    }
    @Override public void save(long houseId,long revision,UtilityBillInput input,NamedUpload upload) {
        if(!access.changeHome(houseId, revision).configured) throw missing();
        validate(input);
        UtilityBill b = input.id()==null ? new UtilityBill() :
            bills.findByIdAndHouseId(input.id(),houseId).orElseThrow(Rules::missing);
        check(b.id==null || b.kind.equals(input.kind()), "Cannot change a saved bill's utility.");
        var duplicate = bills.findByHouseIdAndKindAndPeriodStartAndPeriodEnd(houseId,input.kind(),input.periodStart(),input.periodEnd());
        check(duplicate.isEmpty() || Objects.equals(duplicate.get().id,b.id), "A bill already exists for this utility and period.");
        String hash = null;
        if(upload != null && upload.upload()!=null) {
            check(b.fileName==null, "This bill already has a PDF.");
            try(var doc = reader.open(upload.upload())) {
                hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(upload.upload().content()));
            } catch (IOException | IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid unlocked PDF bill (up to 5 MB and 20 pages).");
            } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
            check(files.countMatchingFile(houseId,hash)==0,"This PDF has already been uploaded for this home.");
            String filename = Objects.toString(upload.name(),"bill.pdf").replace((char)92,'/');
            filename = filename.substring(filename.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]","").strip();
            b.fileName = filename.isBlank() ? "bill.pdf" : filename.substring(0,Math.min(150,filename.length()));
        }
        b.houseId=houseId; b.kind=input.kind(); b.periodStart=input.periodStart(); b.periodEnd=input.periodEnd();
        b.usage=input.usage(); b.unit=input.unit(); b.electricityCost=input.electricityCost();
        b.waterCost=input.waterCost(); b.sewerCost=input.sewerCost(); b.infrastructureCost=input.infrastructureCost();
        bills.save(b);
        if(hash!=null) {
            UtilityBillFile f = new UtilityBillFile(); f.id=b.id; f.fileHash=hash; f.content=upload.upload().content();
            files.save(f);
        }
    }
    @Override public void delete(long houseId,long revision,long id) {
        if(!access.changeHome(houseId, revision).configured) throw missing();
        bills.delete(bills.findByIdAndHouseId(id,houseId).orElseThrow(Rules::missing));
    }
    @Override @Transactional(readOnly=true)
    public Attachment download(long houseId,long id) {
        var bill = bills.findByIdAndHouseId(id,houseId).orElseThrow(Rules::missing);
        var file = files.findById(id).orElseThrow(Rules::missing);
        return new Attachment(bill.fileName,file.content);
    }
}
