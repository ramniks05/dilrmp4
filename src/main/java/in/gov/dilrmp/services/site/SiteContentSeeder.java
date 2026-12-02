package in.gov.dilrmp.services.site;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SiteContentSeeder implements ApplicationRunner {

    @Autowired
    private SiteContentService siteContentService;

    @Override
    public void run(ApplicationArguments args) {
        siteContentService.seedIfEmpty();
    }
}
