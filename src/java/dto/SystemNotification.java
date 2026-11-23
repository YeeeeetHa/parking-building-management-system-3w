package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * System-wide or user-targeted notification.
 * Maps to the {@code system_notification} table.
 */
@Entity
@Table(name = "system_notification")
@Getter
@Setter
@NoArgsConstructor
public class SystemNotification implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "notification_id")
    private Integer notificationId;

    @Basic(optional = false)
    @Column(name = "event_type")
    private String eventType;

    @Basic(optional = false)
    @Column(name = "title")
    private String title;

    @Column(name = "body")
    private String body;

    @Basic(optional = false)
    @Column(name = "target_role")
    private String targetRole = "ALL";

    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    @ManyToOne(optional = true)
    private Customer customer;

    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = true)
    private Staff staff;

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private Integer entityId;

    @Basic(optional = false)
    @Column(name = "is_read")
    private Boolean isRead = Boolean.FALSE;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Override
    public int hashCode() {
        return notificationId != null ? notificationId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof SystemNotification)) {
            return false;
        }
        SystemNotification other = (SystemNotification) object;
        return !((this.notificationId == null && other.notificationId != null)
                || (this.notificationId != null && !this.notificationId.equals(other.notificationId)));
    }

    @Override
    public String toString() {
        return "dto.SystemNotification[ notificationId=" + notificationId + " ]";
    }
}
