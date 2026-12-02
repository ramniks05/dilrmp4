package in.gov.dilrmp.controllers.admin;

import in.gov.dilrmp.models.site.HelpdeskDetail;
import in.gov.dilrmp.models.site.HomeAnnouncement;
import in.gov.dilrmp.models.site.HomeBanner;
import in.gov.dilrmp.models.site.MinistryLink;
import in.gov.dilrmp.models.site.OfficeAddress;
import in.gov.dilrmp.models.site.SupportContact;
import in.gov.dilrmp.models.site.WhatsNewItem;
import in.gov.dilrmp.services.site.SiteContentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("dolr/site")
public class SiteContentAdminController {

    private static final String PAGE = "pages/admin/site_content :: ";

    @Autowired
    private SiteContentService siteContentService;

    @GetMapping("/banners")
    public String banners(@RequestParam(value = "id", required = false) Long id, Model model) {
        return homeContent(id, null, null, null, "banners", model);
    }

    @PostMapping("/banners/save")
    public String saveBanner(HomeBanner form, Model model) {
        siteContentService.saveBanner(form);
        model.addAttribute("message", "Banner saved. The public home page will show the active banners.");
        return homeContent(null, null, null, null, "banners", model);
    }

    @PostMapping("/banners/delete")
    public String deleteBanner(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteBanner(id);
        model.addAttribute("message", "Banner deleted.");
        return homeContent(null, null, null, null, "banners", model);
    }

    @GetMapping("/ministry")
    public String ministry(@RequestParam(value = "id", required = false) Long id, Model model) {
        return homeContent(null, id, null, null, "ministry", model);
    }

    @PostMapping("/ministry/save")
    public String saveMinistry(MinistryLink form, Model model) {
        siteContentService.saveMinistryLink(form);
        model.addAttribute("message", "Ministry link saved. Active links are shown on the public home page.");
        return homeContent(null, null, null, null, "ministry", model);
    }

    @PostMapping("/ministry/delete")
    public String deleteMinistry(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteMinistryLink(id);
        model.addAttribute("message", "Ministry link deleted.");
        return homeContent(null, null, null, null, "ministry", model);
    }

    @GetMapping("/whats-new")
    public String whatsNew(@RequestParam(value = "id", required = false) Long id, Model model) {
        return homeContent(null, null, id, null, "whats-new", model);
    }

    @PostMapping("/whats-new/save")
    public String saveWhatsNew(WhatsNewItem form, Model model) {
        siteContentService.saveWhatsNew(form);
        model.addAttribute("message", "What's New item saved. Active items appear on the public home page.");
        return homeContent(null, null, null, null, "whats-new", model);
    }

    @PostMapping("/whats-new/delete")
    public String deleteWhatsNew(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteWhatsNew(id);
        model.addAttribute("message", "What's New item deleted.");
        return homeContent(null, null, null, null, "whats-new", model);
    }

    @GetMapping("/announcements")
    public String announcements(@RequestParam(value = "id", required = false) Long id, Model model) {
        return homeContent(null, null, null, id, "announcements", model);
    }

    @PostMapping("/announcements/save")
    public String saveAnnouncement(HomeAnnouncement form, Model model) {
        siteContentService.saveAnnouncement(form);
        model.addAttribute("message", "Announcement saved. Only active announcements scroll on the public home page.");
        return homeContent(null, null, null, null, "announcements", model);
    }

    @PostMapping("/announcements/delete")
    public String deleteAnnouncement(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteAnnouncement(id);
        model.addAttribute("message", "Announcement deleted.");
        return homeContent(null, null, null, null, "announcements", model);
    }

    private String homeContent(Long bannerId, Long ministryId, Long whatsNewId, Long announcementId, String tab, Model model) {
        model.addAttribute("banners", siteContentService.allBanners());
        model.addAttribute("bannerForm", siteContentService.banner(bannerId));
        model.addAttribute("ministryLinks", siteContentService.allMinistryLinks());
        model.addAttribute("ministryForm", siteContentService.ministryLink(ministryId));
        model.addAttribute("whatsNewItems", siteContentService.allWhatsNew());
        model.addAttribute("whatsNewForm", siteContentService.whatsNew(whatsNewId));
        model.addAttribute("announcements", siteContentService.allAnnouncements());
        model.addAttribute("announcementForm", siteContentService.announcement(announcementId));
        model.addAttribute("activeTab", tab);
        return PAGE + "home-content";
    }

    @GetMapping("/contacts")
    public String contacts(@RequestParam(value = "id", required = false) Long id,
                           @RequestParam(value = "officeId", required = false) Long officeId,
                           @RequestParam(value = "helpdeskId", required = false) Long helpdeskId,
                           @RequestParam(value = "tab", required = false) String tab,
                           Model model) {
        model.addAttribute("items", siteContentService.allContacts());
        model.addAttribute("form", siteContentService.contact(id));
        model.addAttribute("offices", siteContentService.allOffices());
        model.addAttribute("officeForm", siteContentService.office(officeId));
        model.addAttribute("helpdesks", siteContentService.allHelpdesks());
        model.addAttribute("helpdeskForm", siteContentService.helpdesk(helpdeskId));
        String activeTab = "contacts";
        if (officeId != null || "office".equals(tab)) {
            activeTab = "office";
        } else if (helpdeskId != null || "helpdesk".equals(tab)) {
            activeTab = "helpdesk";
        }
        model.addAttribute("activeTab", activeTab);
        return PAGE + "contacts";
    }

    @PostMapping("/contacts/save")
    public String saveContact(SupportContact form, Model model) {
        siteContentService.saveContact(form);
        model.addAttribute("message", "Contact saved. Active contacts are shown on the Contact Us page.");
        return contacts(null, null, null, "contacts", model);
    }

    @PostMapping("/contacts/delete")
    public String deleteContact(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteContact(id);
        model.addAttribute("message", "Contact deleted.");
        return contacts(null, null, null, "contacts", model);
    }

    @PostMapping("/offices/save")
    public String saveOffice(OfficeAddress form, Model model) {
        siteContentService.saveOffice(form);
        model.addAttribute("message", "Office address saved.");
        return contacts(null, null, null, "office", model);
    }

    @PostMapping("/offices/delete")
    public String deleteOffice(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteOffice(id);
        model.addAttribute("message", "Office address deleted.");
        return contacts(null, null, null, "office", model);
    }

    @PostMapping("/helpdesks/save")
    public String saveHelpdesk(HelpdeskDetail form, Model model) {
        siteContentService.saveHelpdesk(form);
        model.addAttribute("message", "DILRMP-MIS helpdesk saved.");
        return contacts(null, null, null, "helpdesk", model);
    }

    @PostMapping("/helpdesks/delete")
    public String deleteHelpdesk(@RequestParam("id") Long id, Model model) {
        siteContentService.deleteHelpdesk(id);
        model.addAttribute("message", "DILRMP-MIS helpdesk deleted.");
        return contacts(null, null, null, "helpdesk", model);
    }
}
