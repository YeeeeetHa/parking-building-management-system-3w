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
 * Gate operation log entry for a ticket.
 * Maps to the {@code parking_log} table.
 */
@Entity
@Table(name = "parking_log")
@Getter
@Setter
@NoArgsConstructor
public class Parkinglog implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "log_id")
    private Integer logId;

    @Basic(optional = false)
    @Column(name = "action")
    private String action;

    @Basic(optional = false)
    @Column(name = "action_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date actionTime = new Date();

    @Column(name = "camera_id")
    private String cameraId;

    @Column(name = "note")
    private String note;

    @JoinColumn(name = "staff_id", referencedColumnName = "staff_id")
    @ManyToOne(optional = false)
    private Staff staffId;

    @JoinColumn(name = "ticket_id", referencedColumnName = "ticket_id")
    @ManyToOne(optional = false)
    private Ticket ticketId;

    @Override
    public int hashCode() {
        return logId != null ? logId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof Parkinglog)) {
            return false;
        }
        Parkinglog other = (Parkinglog) object;
        return !((this.logId == null && other.logId != null)
                || (this.logId != null && !this.logId.equals(other.logId)));
    }

    @Override
    public String toString() {
        return "dto.Parkinglog[ logId=" + logId + " ]";
    }
}
