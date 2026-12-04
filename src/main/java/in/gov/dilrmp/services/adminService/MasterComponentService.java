package in.gov.dilrmp.services.adminService;

import in.gov.dilrmp.models.admin.MasterComponent;
import in.gov.dilrmp.models.admin.MasterComponentType;
import in.gov.dilrmp.repositories.admin.MasterComponentRepository;
import in.gov.dilrmp.repositories.admin.MasterComponentTypeRepository;
import in.gov.dilrmp.utils.FileUploadProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class MasterComponentService {

    private static final int MAX_NAME_LENGTH = 500;
    private static final int MAX_TYPE_LENGTH = 200;
    private static final long MAX_FILE_BYTES = 10L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("xls", "xlsx", "doc", "docx");

    private final MasterComponentTypeRepository typeRepository;
    private final MasterComponentRepository componentRepository;
    private final FileUploadProperties fileUploadProperties;

    public MasterComponentService(MasterComponentTypeRepository typeRepository,
                                  MasterComponentRepository componentRepository,
                                  FileUploadProperties fileUploadProperties) {
        this.typeRepository = typeRepository;
        this.componentRepository = componentRepository;
        this.fileUploadProperties = fileUploadProperties;
    }

    @Transactional(readOnly = true)
    public List<MasterComponentType> listTypes() {
        return typeRepository.findAllByOrderByTypeNameAsc();
    }

    @Transactional
    public MasterComponentType saveType(String rawName) {
        String name = normalize(rawName);
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Component Type is mandatory.");
        }
        if (name.length() > MAX_TYPE_LENGTH) {
            throw new IllegalArgumentException("Component Type cannot exceed 200 characters.");
        }
        if (typeRepository.findByTypeNameIgnoreCase(name).isPresent()) {
            throw new IllegalArgumentException("This Component Type already exists.");
        }
        MasterComponentType type = new MasterComponentType();
        type.setTypeName(name);
        type.setUpdatedOn(LocalDateTime.now());
        return typeRepository.save(type);
    }

    @Transactional(readOnly = true)
    public MasterComponentType requireType(Long typeId) {
        if (typeId == null) {
            throw new IllegalArgumentException("Select a Component Type.");
        }
        return typeRepository.findById(typeId)
                .orElseThrow(() -> new IllegalArgumentException("Component Type not found."));
    }

    @Transactional(readOnly = true)
    public List<ComponentNode> tree(Long typeId) {
        requireType(typeId);
        List<ComponentNode> nodes = new ArrayList<>();
        List<MasterComponent> roots = componentRepository
                .findByComponentTypeIdAndParentIsNullOrderByDisplayOrderAscIdAsc(typeId);
        for (int i = 0; i < roots.size(); i++) {
            walk(roots.get(i), 0, "", String.valueOf(i + 1), nodes);
        }
        return nodes;
    }

    @Transactional(readOnly = true)
    public List<ComponentNode> parentChoices(Long typeId, Long editingId) {
        List<ComponentNode> nodes = tree(typeId);
        if (editingId == null) {
            return nodes;
        }
        List<ComponentNode> choices = new ArrayList<>();
        boolean skipChildren = false;
        int skipDepth = 0;
        for (ComponentNode node : nodes) {
            if (editingId.equals(node.getId())) {
                skipChildren = true;
                skipDepth = node.getDepth();
                continue;
            }
            if (skipChildren) {
                if (node.getDepth() > skipDepth) {
                    continue;
                }
                skipChildren = false;
            }
            choices.add(node);
        }
        return choices;
    }

    @Transactional(readOnly = true)
    public ComponentForm formFor(Long typeId, Long id, Long parentId) {
        requireType(typeId);
        ComponentForm form = new ComponentForm();
        form.setTypeId(typeId);
        if (id != null) {
            MasterComponent component = componentOfType(id, typeId);
            form.setId(component.getId());
            form.setComponentName(component.getComponentName());
            form.setFileName(component.getFileName());
            form.setParentId(component.getParent() == null ? null : component.getParent().getId());
        } else if (parentId != null) {
            componentOfType(parentId, typeId);
            form.setParentId(parentId);
        }
        return form;
    }

    @Transactional
    public void saveComponent(Long id, Long typeId, Long parentId, String rawName, MultipartFile file) {
        MasterComponentType type = requireType(typeId);
        String name = normalize(rawName);
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Component name is mandatory.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Component name cannot exceed 500 characters.");
        }
        MasterComponent parent = null;
        if (parentId != null) {
            parent = componentOfType(parentId, typeId);
            if (id != null && (id.equals(parentId) || isDescendant(id, parent))) {
                throw new IllegalArgumentException("A component cannot be placed under itself or its own sub-component.");
            }
        }
        assertUniqueName(typeId, parentId, id, name);

        MasterComponent entity;
        LocalDateTime now = LocalDateTime.now();
        if (id == null) {
            entity = new MasterComponent();
            entity.setComponentType(type);
            entity.setDisplayOrder(nextOrder(typeId, parentId));
            entity.setCreatedOn(now);
        } else {
            entity = componentOfType(id, typeId);
        }
        entity.setParent(parent);
        entity.setComponentName(name);
        entity.setUpdatedOn(now);
        String previousStoredName = entity.getStoredFileName();
        if (file != null && !file.isEmpty()) {
            String originalName = originalFileName(file);
            String extension = extensionOf(originalName);
            if (!ALLOWED_EXTENSIONS.contains(extension)) {
                throw new IllegalArgumentException("Upload an Excel or Word file (.xls, .xlsx, .doc, .docx).");
            }
            if (file.getSize() > MAX_FILE_BYTES) {
                throw new IllegalArgumentException("The file must be 10 MB or smaller.");
            }
            byte[] contents;
            try {
                contents = file.getBytes();
            } catch (IOException ex) {
                throw new IllegalArgumentException("Unable to read the Excel or Word file.");
            }
            MasterComponentFileValidator.read(contents, extension);
            String storedName = UUID.randomUUID().toString() + "." + extension;
            try {
                Path target = uploadFolder().resolve(storedName);
                Files.copy(new java.io.ByteArrayInputStream(contents), target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                throw new IllegalArgumentException("Unable to save the Excel or Word file.");
            }
            entity.setFileName(originalName);
            entity.setStoredFileName(storedName);
        }
        componentRepository.save(entity);
        if (file != null && !file.isEmpty() && previousStoredName != null
                && !previousStoredName.equals(entity.getStoredFileName())) {
            deleteStoredFile(previousStoredName);
        }
    }

    @Transactional
    public int uploadComponents(Long typeId, MultipartFile file) {
        requireType(typeId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose an Excel or Word file, then click Upload.");
        }
        String extension = extensionOf(originalFileName(file));
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Upload an Excel or Word file (.xls, .xlsx, .docx).");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("The file must be 10 MB or smaller.");
        }
        byte[] contents;
        try {
            contents = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read the Excel or Word file.");
        }
        List<MasterComponentFileValidator.FileRow> rows = MasterComponentFileValidator.read(contents, extension);
        java.util.Map<String, Long> savedIds = new java.util.LinkedHashMap<>();
        int created = 0;
        for (MasterComponentFileValidator.FileRow row : rows) {
            String serial = row.getSerial().toLowerCase(Locale.ENGLISH);
            String parentSerial = parentSerial(serial);
            Long parentId = null;
            if (parentSerial != null) {
                parentId = savedIds.get(parentSerial);
                if (parentId == null) {
                    throw new IllegalArgumentException("S. No. " + row.getSerial()
                            + " is listed before its parent " + parentSerial + ".");
                }
            }
            Long existingId = findByName(typeId, parentId, row.getComponent());
            if (existingId == null) {
                saveComponent(null, typeId, parentId, row.getComponent(), null);
                existingId = findByName(typeId, parentId, row.getComponent());
                created++;
            }
            savedIds.put(serial, existingId);
        }
        return created;
    }

    private String parentSerial(String serial) {
        int split = serial.lastIndexOf('(');
        if (split <= 0) {
            return null;
        }
        return serial.substring(0, split);
    }

    private Long findByName(Long typeId, Long parentId, String name) {
        List<MasterComponent> siblings = parentId == null
                ? componentRepository.findByComponentTypeIdAndParentIsNullOrderByDisplayOrderAscIdAsc(typeId)
                : componentRepository.findByParentIdOrderByDisplayOrderAscIdAsc(parentId);
        String key = normalize(name).toLowerCase(Locale.ENGLISH);
        for (MasterComponent sibling : siblings) {
            if (key.equals(sibling.getComponentName().trim().toLowerCase(Locale.ENGLISH))) {
                return sibling.getId();
            }
        }
        return null;
    }

    @Transactional(readOnly = true)
    public StoredFile loadFile(Long id, Long typeId) {
        MasterComponent component = componentOfType(id, typeId);
        if (component.getStoredFileName() == null || component.getStoredFileName().isBlank()) {
            throw new IllegalArgumentException("No file is uploaded for this component.");
        }
        Path folder = uploadFolder().toAbsolutePath().normalize();
        Path path = folder.resolve(component.getStoredFileName()).normalize();
        if (!path.startsWith(folder) || !Files.isRegularFile(path)) {
            throw new IllegalArgumentException("The uploaded file could not be found.");
        }
        return new StoredFile(path, component.getFileName(), contentType(component.getFileName()));
    }

    @Transactional
    public void deleteComponent(Long id, Long typeId) {
        MasterComponent component = componentOfType(id, typeId);
        deleteTree(component);
    }

    private void deleteTree(MasterComponent component) {
        List<MasterComponent> children = componentRepository.findByParentIdOrderByDisplayOrderAscIdAsc(component.getId());
        for (MasterComponent child : children) {
            deleteTree(child);
        }
        deleteStoredFile(component.getStoredFileName());
        componentRepository.delete(component);
    }

    private Path uploadFolder() {
        String base = fileUploadProperties.getBaseDirectory();
        if (base == null || base.isBlank()) {
            base = System.getProperty("user.dir");
        }
        Path folder = Paths.get(base, "master-components");
        try {
            Files.createDirectories(folder);
            return folder;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to create the upload folder.");
        }
    }

    private void deleteStoredFile(String storedName) {
        if (storedName == null || storedName.isBlank() || storedName.contains("..") || storedName.contains("/")
                || storedName.contains("\\")) {
            return;
        }
        try {
            Files.deleteIfExists(uploadFolder().resolve(storedName));
        } catch (IOException ex) {
            // The component record is still removed when the file is already gone.
        }
    }

    private String originalFileName(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Upload an Excel or Word file (.xls, .xlsx, .doc, .docx).");
        }
        name = Paths.get(name).getFileName().toString().trim();
        if (name.length() > 255) {
            name = name.substring(name.length() - 255);
        }
        return name;
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ENGLISH);
    }

    private String contentType(String fileName) {
        String extension = extensionOf(fileName == null ? "" : fileName);
        if ("xlsx".equals(extension)) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        if ("xls".equals(extension)) {
            return "application/vnd.ms-excel";
        }
        if ("docx".equals(extension)) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        return "application/msword";
    }

    private void walk(MasterComponent component, int depth, String parentPath, String serialLabel, List<ComponentNode> nodes) {
        String path = parentPath.isEmpty() ? component.getComponentName() : parentPath + " > " + component.getComponentName();
        ComponentNode node = new ComponentNode();
        node.setId(component.getId());
        node.setName(component.getComponentName());
        node.setParentId(component.getParent() == null ? null : component.getParent().getId());
        node.setDepth(depth);
        node.setPath(path);
        node.setSerialLabel(serialLabel);
        node.setCreatedOn(component.getCreatedOn() != null ? component.getCreatedOn() : component.getUpdatedOn());
        nodes.add(node);
        List<MasterComponent> children = componentRepository.findByParentIdOrderByDisplayOrderAscIdAsc(component.getId());
        for (int i = 0; i < children.size(); i++) {
            walk(children.get(i), depth + 1, path, serialLabel + childToken(depth + 1, i + 1), nodes);
        }
    }

    private String childToken(int depth, int index) {
        int kind = (depth - 1) % 4;
        if (kind == 0) {
            return "(" + letters(index) + ")";
        }
        if (kind == 1) {
            return "(" + roman(index) + ")";
        }
        if (kind == 2) {
            return "(" + letters(index).toLowerCase(Locale.ENGLISH) + ")";
        }
        return "(" + index + ")";
    }

    private String letters(int index) {
        StringBuilder value = new StringBuilder();
        int number = index;
        while (number > 0) {
            number--;
            value.insert(0, (char) ('A' + (number % 26)));
            number /= 26;
        }
        return value.toString();
    }

    private String roman(int index) {
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] symbols = {"m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i"};
        StringBuilder value = new StringBuilder();
        int number = index;
        for (int i = 0; i < values.length && number > 0; i++) {
            while (number >= values[i]) {
                value.append(symbols[i]);
                number -= values[i];
            }
        }
        return value.toString();
    }

    private MasterComponent componentOfType(Long id, Long typeId) {
        MasterComponent component = componentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Component not found."));
        if (component.getComponentType() == null || !typeId.equals(component.getComponentType().getId())) {
            throw new IllegalArgumentException("Component does not belong to the selected type.");
        }
        return component;
    }

    private boolean isDescendant(Long ancestorId, MasterComponent node) {
        MasterComponent current = node;
        while (current != null) {
            if (ancestorId.equals(current.getId())) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private void assertUniqueName(Long typeId, Long parentId, Long currentId, String name) {
        List<MasterComponent> siblings = parentId == null
                ? componentRepository.findByComponentTypeIdAndParentIsNullOrderByDisplayOrderAscIdAsc(typeId)
                : componentRepository.findByParentIdOrderByDisplayOrderAscIdAsc(parentId);
        String key = name.toLowerCase(Locale.ENGLISH);
        for (MasterComponent sibling : siblings) {
            if (currentId != null && currentId.equals(sibling.getId())) {
                continue;
            }
            if (key.equals(sibling.getComponentName().trim().toLowerCase(Locale.ENGLISH))) {
                throw new IllegalArgumentException("A component with this name already exists under the same parent.");
            }
        }
    }

    private int nextOrder(Long typeId, Long parentId) {
        if (parentId == null) {
            return componentRepository.findMaxRootOrder(typeId) + 1;
        }
        return componentRepository.findMaxChildOrder(parentId) + 1;
    }

    private String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("\\s+", " ");
    }

    public static class ComponentNode {
        private Long id;
        private String name;
        private Long parentId;
        private int depth;
        private String path;
        private String serialLabel;
        private LocalDateTime createdOn;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Long getParentId() { return parentId; }
        public void setParentId(Long parentId) { this.parentId = parentId; }
        public int getDepth() { return depth; }
        public void setDepth(int depth) { this.depth = depth; }
        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        public String getSerialLabel() { return serialLabel; }
        public void setSerialLabel(String serialLabel) { this.serialLabel = serialLabel; }
        public LocalDateTime getCreatedOn() { return createdOn; }
        public void setCreatedOn(LocalDateTime createdOn) { this.createdOn = createdOn; }
    }

    public static class ComponentForm {
        private Long id;
        private Long typeId;
        private Long parentId;
        private String componentName = "";
        private String fileName;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getTypeId() { return typeId; }
        public void setTypeId(Long typeId) { this.typeId = typeId; }
        public Long getParentId() { return parentId; }
        public void setParentId(Long parentId) { this.parentId = parentId; }
        public String getComponentName() { return componentName; }
        public void setComponentName(String componentName) { this.componentName = componentName; }
        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }
        public boolean isUpdate() { return id != null; }
    }

    public static class StoredFile {
        private final Path path;
        private final String fileName;
        private final String contentType;

        public StoredFile(Path path, String fileName, String contentType) {
            this.path = path;
            this.fileName = fileName;
            this.contentType = contentType;
        }

        public Path getPath() { return path; }
        public String getFileName() { return fileName; }
        public String getContentType() { return contentType; }
    }
}
