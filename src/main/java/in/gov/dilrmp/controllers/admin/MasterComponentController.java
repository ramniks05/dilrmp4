package in.gov.dilrmp.controllers.admin;

import in.gov.dilrmp.models.user.Role;
import in.gov.dilrmp.services.adminService.MasterComponentService;
import in.gov.dilrmp.services.adminService.MasterComponentService.ComponentForm;
import in.gov.dilrmp.services.adminService.MasterComponentService.StoredFile;
import in.gov.dilrmp.services.user.UserService;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/dolr/master-components")
public class MasterComponentController {

    private final MasterComponentService service;
    private final LoogedInUserUtility loogedInUserUtility;

    public MasterComponentController(MasterComponentService service, LoogedInUserUtility loogedInUserUtility) {
        this.service = service;
        this.loogedInUserUtility = loogedInUserUtility;
    }

    @GetMapping
    public String page(@RequestParam(value = "typeId", required = false) String typeId,
                       @RequestParam(value = "id", required = false) String id,
                       @RequestParam(value = "parentId", required = false) String parentId,
                       Model model) {
        if (!isAdmin()) {
            return "redirect:/loginPage";
        }
        Long type = longOrNull(typeId);
        Long componentId = longOrNull(id);
        Long parent = longOrNull(parentId);
        String error = null;
        ComponentForm form = new ComponentForm();
        form.setTypeId(type);
        form.setParentId(parent);
        if (type != null && (componentId != null || parent != null)) {
            try {
                form = service.formFor(type, componentId, parent);
            } catch (IllegalArgumentException ex) {
                error = ex.getMessage();
            }
        }
        prepare(model, type, form, error, null);
        return "pages/admin/master_components :: page";
    }

    @PostMapping("/type")
    public String saveType(@RequestParam(value = "typeName", required = false) String typeName, Model model) {
        if (!isAdmin()) {
            return "redirect:/loginPage";
        }
        try {
            Long typeId = service.saveType(typeName).getId();
            ComponentForm form = new ComponentForm();
            form.setTypeId(typeId);
            prepare(model, typeId, form, null, "Component Type saved.");
        } catch (IllegalArgumentException ex) {
            prepare(model, null, new ComponentForm(), ex.getMessage(), null);
        }
        return "pages/admin/master_components :: page";
    }

    @GetMapping("/file")
    public ResponseEntity<Resource> download(@RequestParam("id") Long id,
                                             @RequestParam("typeId") Long typeId) {
        if (!isAdmin()) {
            return ResponseEntity.status(HttpServletResponse.SC_UNAUTHORIZED).build();
        }
        try {
            StoredFile stored = service.loadFile(id, typeId);
            String downloadName = stored.getFileName() == null ? "component" : stored.getFileName().replace("\"", "");
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + downloadName + "\"")
                    .contentType(MediaType.parseMediaType(stored.getContentType()))
                    .body(new FileSystemResource(stored.getPath()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/upload")
    public String upload(@RequestParam(value = "typeId", required = false) String typeId,
                         @RequestParam(value = "file", required = false) MultipartFile file,
                         Model model) {
        if (!isAdmin()) {
            return "redirect:/loginPage";
        }
        Long type = longOrNull(typeId);
        ComponentForm form = new ComponentForm();
        form.setTypeId(type);
        try {
            int created = service.uploadComponents(type, file);
            String message = created == 0
                    ? "Upload checked. Those components are already saved for this Component Type."
                    : created + " component(s) uploaded.";
            prepare(model, type, form, null, message);
        } catch (IllegalArgumentException ex) {
            prepare(model, type, form, ex.getMessage(), null);
        }
        return "pages/admin/master_components :: page";
    }

    @PostMapping("/save")
    public String save(@RequestParam(value = "id", required = false) String id,
                       @RequestParam(value = "typeId", required = false) String typeId,
                       @RequestParam(value = "parentId", required = false) String parentId,
                       @RequestParam(value = "componentName", required = false) String componentName,
                       @RequestParam(value = "file", required = false) MultipartFile file,
                       Model model) {
        if (!isAdmin()) {
            return "redirect:/loginPage";
        }
        Long componentId = longOrNull(id);
        Long type = longOrNull(typeId);
        Long parent = longOrNull(parentId);
        ComponentForm form = new ComponentForm();
        form.setId(componentId);
        form.setTypeId(type);
        form.setParentId(parent);
        form.setComponentName(componentName == null ? "" : componentName);
        try {
            service.saveComponent(componentId, type, parent, componentName, file);
            ComponentForm cleared = new ComponentForm();
            cleared.setTypeId(type);
            prepare(model, type, cleared, null, componentId == null ? "Component saved." : "Component updated.");
        } catch (IllegalArgumentException ex) {
            prepare(model, type, form, ex.getMessage(), null);
        }
        return "pages/admin/master_components :: page";
    }

    @PostMapping("/delete")
    public String delete(@RequestParam("id") Long id,
                         @RequestParam("typeId") Long typeId,
                         Model model) {
        if (!isAdmin()) {
            return "redirect:/loginPage";
        }
        ComponentForm form = new ComponentForm();
        form.setTypeId(typeId);
        try {
            service.deleteComponent(id, typeId);
            prepare(model, typeId, form, null, "Component deleted.");
        } catch (IllegalArgumentException ex) {
            prepare(model, typeId, form, ex.getMessage(), null);
        }
        return "pages/admin/master_components :: page";
    }

    private void prepare(Model model, Long typeId, ComponentForm form, String errorMessage, String successMessage) {
        model.addAttribute("types", service.listTypes());
        model.addAttribute("selectedTypeId", typeId);
        model.addAttribute("form", form);
        model.addAttribute("nodes", typeId == null ? java.util.List.of() : safeTree(typeId));
        model.addAttribute("parentChoices", typeId == null ? java.util.List.of() : safeParents(typeId, form.getId()));
        model.addAttribute("errorMessage", errorMessage);
        model.addAttribute("successMessage", successMessage);
    }

    private java.util.List<MasterComponentService.ComponentNode> safeTree(Long typeId) {
        try {
            return service.tree(typeId);
        } catch (IllegalArgumentException ex) {
            return java.util.List.of();
        }
    }

    private java.util.List<MasterComponentService.ComponentNode> safeParents(Long typeId, Long editingId) {
        try {
            return service.parentChoices(typeId, editingId);
        } catch (IllegalArgumentException ex) {
            return java.util.List.of();
        }
    }

    private Long longOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return Long.valueOf(raw.trim());
    }

    private boolean isAdmin() {
        UserService user = loogedInUserUtility.getLoggedinUser();
        return user != null && Role.USER_ROLE_ADMIN.equals(user.getRole());
    }
}
