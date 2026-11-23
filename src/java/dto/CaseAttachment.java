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
 * File attachment linked to a {@link SupportCase}.
 * Maps to the {@code case_attachment} table.
 */
@Entity
@Table(name = "case_attachment")
@Getter
@Setter
@NoArgsConstructor
public class CaseAttachment implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "attachment_id")
    private Integer attachmentId;

    @JoinColumn(name = "case_id", referencedColumnName = "case_id")
    @ManyToOne(optional = false)
    private SupportCase supportCase;

    @Basic(optional = false)
    @Column(name = "file_name")
    private String fileName;

    @Basic(optional = false)
    @Column(name = "file_path")
    private String filePath;

    @Basic(optional = false)
    @Column(name = "file_type")
    private String fileType;

    @Basic(optional = false)
    @Column(name = "file_size_bytes")
    private Integer fileSizeBytes;

    @Basic(optional = false)
    @Column(name = "uploaded_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date uploadedAt = new Date();

    @Override
    public int hashCode() {
        return attachmentId != null ? attachmentId.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof CaseAttachment)) {
            return false;
        }
        CaseAttachment other = (CaseAttachment) object;
        return !((this.attachmentId == null && other.attachmentId != null)
                || (this.attachmentId != null && !this.attachmentId.equals(other.attachmentId)));
    }

    @Override
    public String toString() {
        return "dto.CaseAttachment[ attachmentId=" + attachmentId + " ]";
    }
}
