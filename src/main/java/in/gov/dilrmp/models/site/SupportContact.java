package in.gov.dilrmp.models.site;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "support_contact")
public class SupportContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String role;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 200)
    private String designation;

    @Column(length = 200)
    private String email;

    @Column(length = 80)
    private String phone;

    @Column(name = "phone_tel", length = 40)
    private String phoneTel;

    @Column(length = 80)
    private String phone2;

    @Column(name = "phone2_tel", length = 40)
    private String phone2Tel;

    @Column(length = 8)
    private String initials;

    @Column(length = 20)
    private String tone;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active = true;
}
