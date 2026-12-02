package in.gov.dilrmp.services.site;

import in.gov.dilrmp.models.site.HelpdeskDetail;
import in.gov.dilrmp.models.site.HomeAnnouncement;
import in.gov.dilrmp.models.site.HomeBanner;
import in.gov.dilrmp.models.site.MinistryLink;
import in.gov.dilrmp.models.site.OfficeAddress;
import in.gov.dilrmp.models.site.SupportContact;
import in.gov.dilrmp.models.site.WhatsNewItem;
import in.gov.dilrmp.repositories.site.HelpdeskDetailRepository;
import in.gov.dilrmp.repositories.site.HomeAnnouncementRepository;
import in.gov.dilrmp.repositories.site.HomeBannerRepository;
import in.gov.dilrmp.repositories.site.MinistryLinkRepository;
import in.gov.dilrmp.repositories.site.OfficeAddressRepository;
import in.gov.dilrmp.repositories.site.SupportContactRepository;
import in.gov.dilrmp.repositories.site.WhatsNewItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SiteContentService {

    @Autowired
    private HomeBannerRepository bannerRepository;
    @Autowired
    private MinistryLinkRepository ministryLinkRepository;
    @Autowired
    private WhatsNewItemRepository whatsNewItemRepository;
    @Autowired
    private HomeAnnouncementRepository announcementRepository;
    @Autowired
    private SupportContactRepository supportContactRepository;
    @Autowired
    private OfficeAddressRepository officeAddressRepository;
    @Autowired
    private HelpdeskDetailRepository helpdeskDetailRepository;

    @Transactional
    public void seedIfEmpty() {
        if (bannerRepository.count() == 0) {
            bannerRepository.save(banner(
                    "https://ccps.digifootprint.gov.in/static//uploads/2026/02/cceaa52f7354f4b0f8c3a9a780cd0bc9.jpg",
                    "DILRMP highlight banner", null, null, null, 1800, 600, 1));
            bannerRepository.save(banner(
                    "https://master-dolr.digifootprint.gov.in/static/uploads/2025/09/fb1775c8933ad1fb7b7d09410783c193.jpeg",
                    "Hon'ble Minister of Rural Development addressed Ministry officials at Karmchari Sankalp Sammelan on 18 August 2026 at C. Subramanian Hall, Pusa Institute, New Delhi.",
                    null, null, null, 1800, 600, 2));
            bannerRepository.save(banner(
                    "https://master-dolr.digifootprint.gov.in/static/uploads/2026/10/b445715d067d1fd83587b3c223afa145-768x512.jpeg",
                    "Release of operational guidelines of DILRMP 3.0 by Hon'ble Minister of Rural Development on 10th September, 2026.",
                    "Release of operational guidelines of DILRMP 3.0",
                    "by Hon'ble Minister of Rural Development on 10th September, 2026",
                    "10.09.2026", 768, 512, 3));
        }
        if (ministryLinkRepository.count() == 0) {
            ministryLinkRepository.save(ministry(
                    "Shri Shivraj Singh Chouhan",
                    "Minister of Rural Development, Agriculture & Farmers Welfare",
                    "https://master-dolr.digifootprint.gov.in/static/uploads/2025/09/ac3c31e6ea09936b282bfe8c0d5a76d9.jpg",
                    1));
            ministryLinkRepository.save(ministry(
                    "Dr. Chandra Sekhar Pemmasani",
                    "Minister of State for Rural Development & Communications",
                    "https://master-dolr.digifootprint.gov.in/static/uploads/2025/09/a3af7d4ef6527834fa82f6515fa92e45.jpg",
                    2));
            ministryLinkRepository.save(ministry(
                    "Shri Kamlesh Paswan",
                    "Minister of State for Rural Development",
                    "https://master-dolr.digifootprint.gov.in/static/uploads/2025/09/d03838e14f62a18a27ab0f4b7af2d489.jpg",
                    3));
        }
        if (whatsNewItemRepository.count() == 0) {
            whatsNewItemRepository.save(news("MIS Dashboard opened for public view.", 1));
            whatsNewItemRepository.save(news("States and Union Territories may update physical progress after signing in.", 2));
            whatsNewItemRepository.save(news("Progress reports are available for download in PDF and Excel.", 3));
        }
        if (announcementRepository.count() == 0) {
            announcementRepository.save(announcement("MIS Dashboard opened for public view.", 1));
            announcementRepository.save(announcement("States and Union Territories may update physical progress after signing in.", 2));
            announcementRepository.save(announcement("Progress reports are available for download in PDF and Excel.", 3));
        }
        if (supportContactRepository.count() == 0) {
            supportContactRepository.save(contact(
                    "Director", "Shri Amit Kumar Singh", null,
                    "amitkumarsingh[at]ord[dot]gov[dot]in",
                    "011-24011527", "+911124011527",
                    null, null, "AS", "navy", 1));
            supportContactRepository.save(contact(
                    "Technical Support for MIS", "Dr. Ganesh Khadanga", "Scientist-F and HOD",
                    "ganesh[at]nic[dot]in",
                    "+91-11-23063224", "+911123063224",
                    "+91-11-23063272", "+911123063272", "GK", "saffron", 2));
            supportContactRepository.save(contact(
                    "Technical Support for MIS", "Ramesh Kumar", "Project Manager",
                    "support-dilrmp[at]gov[dot]in",
                    "+91-11-23065802", "+911123065802",
                    null, null, "RK", "green", 3));
        }
        if (officeAddressRepository.count() == 0) {
            OfficeAddress office = new OfficeAddress();
            office.setAddress("Department of Land Resources, Ministry of Rural Development, Government of India, "
                    + "Kartavya Bhavan-3, Dr. Rajendra Prasad Road, New Delhi-110001");
            office.setSortOrder(1);
            office.setActive(true);
            officeAddressRepository.save(office);
        }
        if (helpdeskDetailRepository.count() == 0) {
            HelpdeskDetail helpdesk = new HelpdeskDetail();
            helpdesk.setPhone("011-23063224");
            helpdesk.setPhoneTel("+911123063224");
            helpdesk.setEmail("support-dilrmp[at]gov[dot]in");
            helpdesk.setSortOrder(1);
            helpdesk.setActive(true);
            helpdeskDetailRepository.save(helpdesk);
        }
    }

    public List<HomeBanner> activeBanners() {
        return bannerRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<HomeBanner> allBanners() {
        return bannerRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public HomeBanner banner(Long id) {
        if (id == null) {
            HomeBanner banner = new HomeBanner();
            banner.setActive(true);
            banner.setSortOrder(allBanners().size() + 1);
            banner.setImageWidth(1800);
            banner.setImageHeight(600);
            return banner;
        }
        return bannerRepository.findById(id).orElseGet(() -> banner(null));
    }

    @Transactional
    public void saveBanner(HomeBanner form) {
        HomeBanner banner = form.getId() == null
                ? new HomeBanner()
                : bannerRepository.findById(form.getId()).orElseGet(HomeBanner::new);
        banner.setImageUrl(trim(form.getImageUrl()));
        banner.setAltText(trim(form.getAltText()));
        banner.setTitle(trimToNull(form.getTitle()));
        banner.setCaption(trimToNull(form.getCaption()));
        banner.setCaptionDate(trimToNull(form.getCaptionDate()));
        banner.setImageWidth(form.getImageWidth() == null ? 1800 : form.getImageWidth());
        banner.setImageHeight(form.getImageHeight() == null ? 600 : form.getImageHeight());
        banner.setSortOrder(form.getSortOrder());
        banner.setActive(form.isActive());
        bannerRepository.save(banner);
    }

    @Transactional
    public void deleteBanner(Long id) {
        if (id != null) {
            bannerRepository.deleteById(id);
        }
    }

    public List<MinistryLink> activeMinistryLinks() {
        return ministryLinkRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<MinistryLink> allMinistryLinks() {
        return ministryLinkRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public MinistryLink ministryLink(Long id) {
        if (id == null) {
            MinistryLink link = new MinistryLink();
            link.setActive(true);
            link.setSortOrder(allMinistryLinks().size() + 1);
            return link;
        }
        return ministryLinkRepository.findById(id).orElseGet(() -> ministryLink(null));
    }

    @Transactional
    public void saveMinistryLink(MinistryLink form) {
        MinistryLink link = form.getId() == null
                ? new MinistryLink()
                : ministryLinkRepository.findById(form.getId()).orElseGet(MinistryLink::new);
        link.setName(trim(form.getName()));
        link.setDesignation(trimToNull(form.getDesignation()));
        link.setImageUrl(trim(form.getImageUrl()));
        link.setLinkUrl(trimToNull(form.getLinkUrl()));
        link.setSortOrder(form.getSortOrder());
        link.setActive(form.isActive());
        ministryLinkRepository.save(link);
    }

    @Transactional
    public void deleteMinistryLink(Long id) {
        if (id != null) {
            ministryLinkRepository.deleteById(id);
        }
    }

    public List<WhatsNewItem> activeWhatsNew() {
        return whatsNewItemRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<WhatsNewItem> allWhatsNew() {
        return whatsNewItemRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public WhatsNewItem whatsNew(Long id) {
        if (id == null) {
            WhatsNewItem item = new WhatsNewItem();
            item.setActive(true);
            item.setSortOrder(allWhatsNew().size() + 1);
            return item;
        }
        return whatsNewItemRepository.findById(id).orElseGet(() -> whatsNew(null));
    }

    @Transactional
    public void saveWhatsNew(WhatsNewItem form) {
        WhatsNewItem item = form.getId() == null
                ? new WhatsNewItem()
                : whatsNewItemRepository.findById(form.getId()).orElseGet(WhatsNewItem::new);
        item.setText(trim(form.getText()));
        item.setLinkUrl(trimToNull(form.getLinkUrl()));
        item.setSortOrder(form.getSortOrder());
        item.setActive(form.isActive());
        whatsNewItemRepository.save(item);
    }

    @Transactional
    public void deleteWhatsNew(Long id) {
        if (id != null) {
            whatsNewItemRepository.deleteById(id);
        }
    }

    public List<HomeAnnouncement> activeAnnouncements() {
        return announcementRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<HomeAnnouncement> allAnnouncements() {
        return announcementRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public HomeAnnouncement announcement(Long id) {
        if (id == null) {
            HomeAnnouncement item = new HomeAnnouncement();
            item.setActive(true);
            item.setSortOrder(allAnnouncements().size() + 1);
            return item;
        }
        return announcementRepository.findById(id).orElseGet(() -> announcement(null));
    }

    @Transactional
    public void saveAnnouncement(HomeAnnouncement form) {
        HomeAnnouncement item = form.getId() == null
                ? new HomeAnnouncement()
                : announcementRepository.findById(form.getId()).orElseGet(HomeAnnouncement::new);
        item.setText(trim(form.getText()));
        item.setLinkUrl(trimToNull(form.getLinkUrl()));
        item.setSortOrder(form.getSortOrder());
        item.setActive(form.isActive());
        announcementRepository.save(item);
    }

    @Transactional
    public void deleteAnnouncement(Long id) {
        if (id != null) {
            announcementRepository.deleteById(id);
        }
    }

    public List<SupportContact> activeContacts() {
        return supportContactRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<SupportContact> allContacts() {
        return supportContactRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public SupportContact contact(Long id) {
        if (id == null) {
            SupportContact contact = new SupportContact();
            contact.setActive(true);
            contact.setTone("navy");
            contact.setSortOrder(allContacts().size() + 1);
            return contact;
        }
        return supportContactRepository.findById(id).orElseGet(() -> contact(null));
    }

    @Transactional
    public void saveContact(SupportContact form) {
        SupportContact contact = form.getId() == null
                ? new SupportContact()
                : supportContactRepository.findById(form.getId()).orElseGet(SupportContact::new);
        contact.setRole(trim(form.getRole()));
        contact.setName(trim(form.getName()));
        contact.setDesignation(trimToNull(form.getDesignation()));
        contact.setEmail(trimToNull(form.getEmail()));
        contact.setPhone(trimToNull(form.getPhone()));
        contact.setPhoneTel(trimToNull(form.getPhoneTel()));
        contact.setPhone2(trimToNull(form.getPhone2()));
        contact.setPhone2Tel(trimToNull(form.getPhone2Tel()));
        contact.setInitials(trimToNull(form.getInitials()));
        contact.setTone(trimToNull(form.getTone()) == null ? "navy" : trim(form.getTone()));
        contact.setSortOrder(form.getSortOrder());
        contact.setActive(form.isActive());
        supportContactRepository.save(contact);
    }

    @Transactional
    public void deleteContact(Long id) {
        if (id != null) {
            supportContactRepository.deleteById(id);
        }
    }

    public List<OfficeAddress> activeOffices() {
        return officeAddressRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<OfficeAddress> allOffices() {
        return officeAddressRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public OfficeAddress office(Long id) {
        if (id == null) {
            OfficeAddress office = new OfficeAddress();
            office.setActive(true);
            office.setSortOrder(allOffices().size() + 1);
            return office;
        }
        return officeAddressRepository.findById(id).orElseGet(() -> office(null));
    }

    @Transactional
    public void saveOffice(OfficeAddress form) {
        OfficeAddress office = form.getId() == null
                ? new OfficeAddress()
                : officeAddressRepository.findById(form.getId()).orElseGet(OfficeAddress::new);
        office.setAddress(trim(form.getAddress()));
        office.setSortOrder(form.getSortOrder());
        office.setActive(form.isActive());
        officeAddressRepository.save(office);
    }

    @Transactional
    public void deleteOffice(Long id) {
        if (id != null) {
            officeAddressRepository.deleteById(id);
        }
    }

    public List<HelpdeskDetail> activeHelpdesks() {
        return helpdeskDetailRepository.findByActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<HelpdeskDetail> allHelpdesks() {
        return helpdeskDetailRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public HelpdeskDetail helpdesk(Long id) {
        if (id == null) {
            HelpdeskDetail helpdesk = new HelpdeskDetail();
            helpdesk.setActive(true);
            helpdesk.setSortOrder(allHelpdesks().size() + 1);
            return helpdesk;
        }
        return helpdeskDetailRepository.findById(id).orElseGet(() -> helpdesk(null));
    }

    @Transactional
    public void saveHelpdesk(HelpdeskDetail form) {
        HelpdeskDetail helpdesk = form.getId() == null
                ? new HelpdeskDetail()
                : helpdeskDetailRepository.findById(form.getId()).orElseGet(HelpdeskDetail::new);
        helpdesk.setPhone(trimToNull(form.getPhone()));
        helpdesk.setPhoneTel(trimToNull(form.getPhoneTel()));
        helpdesk.setEmail(trimToNull(form.getEmail()));
        helpdesk.setSortOrder(form.getSortOrder());
        helpdesk.setActive(form.isActive());
        helpdeskDetailRepository.save(helpdesk);
    }

    @Transactional
    public void deleteHelpdesk(Long id) {
        if (id != null) {
            helpdeskDetailRepository.deleteById(id);
        }
    }

    private HomeBanner banner(String url, String alt, String title, String caption, String date,
                              int width, int height, int order) {
        HomeBanner banner = new HomeBanner();
        banner.setImageUrl(url);
        banner.setAltText(alt);
        banner.setTitle(title);
        banner.setCaption(caption);
        banner.setCaptionDate(date);
        banner.setImageWidth(width);
        banner.setImageHeight(height);
        banner.setSortOrder(order);
        banner.setActive(true);
        return banner;
    }

    private MinistryLink ministry(String name, String designation, String imageUrl, int order) {
        MinistryLink link = new MinistryLink();
        link.setName(name);
        link.setDesignation(designation);
        link.setImageUrl(imageUrl);
        link.setSortOrder(order);
        link.setActive(true);
        return link;
    }

    private WhatsNewItem news(String text, int order) {
        WhatsNewItem item = new WhatsNewItem();
        item.setText(text);
        item.setSortOrder(order);
        item.setActive(true);
        return item;
    }

    private HomeAnnouncement announcement(String text, int order) {
        HomeAnnouncement item = new HomeAnnouncement();
        item.setText(text);
        item.setSortOrder(order);
        item.setActive(true);
        return item;
    }

    private SupportContact contact(String role, String name, String designation, String email,
                                   String phone, String phoneTel, String phone2, String phone2Tel,
                                   String initials, String tone, int order) {
        SupportContact contact = new SupportContact();
        contact.setRole(role);
        contact.setName(name);
        contact.setDesignation(designation);
        contact.setEmail(email);
        contact.setPhone(phone);
        contact.setPhoneTel(phoneTel);
        contact.setPhone2(phone2);
        contact.setPhone2Tel(phone2Tel);
        contact.setInitials(initials);
        contact.setTone(tone);
        contact.setSortOrder(order);
        contact.setActive(true);
        return contact;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
