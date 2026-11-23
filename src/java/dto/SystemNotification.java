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
 * Represents a system-wide or targeted notification for administrative staff and customers.
 * Used for facility updates, issue alerts, overstay warnings, and operational events.
 * Maps to the "System_notification" database table.
 */
@Entity
@Table(name = "System_notification")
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

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private Integer entityId;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();

    @Basic(optional = false)
    @Column(name = "is_read")
    private Boolean isRead = false;

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (notificationId != null ? notificationId.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof SystemNotification)) {
            return false;
        }
        SystemNotification other = (SystemNotification) object;
        if ((this.notificationId == null && other.notificationId != null) || (this.notificationId != null && !this.notificationId.equals(other.notificationId))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.SystemNotification[ notificationId=" + notificationId + " ]";
    }
}
