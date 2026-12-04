package in.gov.dilrmp.models.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "master_component")
@Getter
@Setter
@NoArgsConstructor
public class MasterComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_type_id", nullable = false)
    private MasterComponentType componentType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private MasterComponent parent;

    @Column(name = "component_name", nullable = false, length = 500)
    private String componentName;

    @Column(name = "file_name", length = 255)
    private String fileName;

    @Column(name = "stored_file_name", length = 255)
    private String storedFileName;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Column(name = "created_on")
    private LocalDateTime createdOn;

    @Column(name = "updated_on")
    private LocalDateTime updatedOn;
}
