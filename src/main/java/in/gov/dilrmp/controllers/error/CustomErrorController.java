package in.gov.dilrmp.controllers.error;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpServletRequest;

@Controller
public class CustomErrorController {

    private static final Logger logger = LoggerFactory.getLogger(CustomErrorController.class);

    @GetMapping("/error")
    public String handleError(HttpServletRequest request) {
        Object status = request.getAttribute("jakarta.servlet.error.status_code");
        if (status == null) {
            status = request.getAttribute("javax.servlet.error.status_code");
        }
        Object failure = request.getAttribute("jakarta.servlet.error.exception");
        if (failure == null) {
            failure = request.getAttribute("javax.servlet.error.exception");
        }
        Throwable throwable = failure instanceof Throwable ? (Throwable) failure : null;
        logger.error("Error page for {} status {}", request.getAttribute("jakarta.servlet.error.request_uri"), status,
                throwable);

        Integer statusCode = status instanceof Integer ? (Integer) status : null;
        if (statusCode != null) {
            switch (statusCode) {
                case 403:
                    return "pages/error/403";
                case 404:
                    return "pages/error/404";
                case 500:
                    return "pages/error/500";
                case 400:
                    return "pages/error/400";
                default:
                    return "pages/error/error";
            }
        }

        return "pages/error/error";
    }


}
