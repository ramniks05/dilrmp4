package in.gov.dilrmp.controllers.physicalProgressReports;

import in.gov.dilrmp.services.physicalProgressServices.CellHistoryService;
import in.gov.dilrmp.services.physicalProgressServices.CellHistoryService.Level;
import in.gov.dilrmp.services.physicalProgressServices.StateReportsAsOnDateService.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Value history of one physical progress report cell, opened by clicking the cell. */
@RestController
public class CellHistoryController {

    @Autowired
    CellHistoryService cellHistoryService;

    @GetMapping("/physicalProgressReports/cell-history")
    public CellHistoryService.Result cellHistory(@RequestParam("component") Component component,
                                                 @RequestParam("level") Level level,
                                                 @RequestParam("id") long id,
                                                 @RequestParam("field") String field,
                                                 @RequestParam(name = "shown", required = false) String shown,
                                                 @RequestParam(name = "asOnDate", required = false)
                                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOnDate) {
        return cellHistoryService.getHistory(component, level, id, field, shown, asOnDate);
    }
}
