package in.gov.dilrmp.controllers.finance;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class FinanceHomeController {

    @GetMapping("/finance")
    public String financeHome() {
        return "pages/finance/finance_home";
    }
}
