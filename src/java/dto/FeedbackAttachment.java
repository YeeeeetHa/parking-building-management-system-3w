package dto;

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
import javax.xml.bind.annotation.XmlRootElement;

/**
 * Represents an uploaded file attachment associated with a customer feedback entry.
 * Stores metadata about the file (name, path, type, size) while the actual file
 * resides on the server filesystem under {@code web/uploads/feedback/{feedbackId}/}.
 *
 * <p>Maps to the "FeedbackAttachment" database table.</p>
 */
@Entity
@Table(name = "FeedbackAttachment")
@XmlRootElement
public class FeedbackAttachment implements Serializable {

    private static final long serialVersionUID = 1L;

    /* ── Fields ─────────────────────────────────────── */

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "attachment_id")
    private Integer attachmentId;

    @JoinColumn(name = "feedback_id", referencedColumnName = "feedback_id")
    @ManyToOne(optional = false)
    private Feedback feedback;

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
    @Column(name = "file_size")
    private Long fileSize;

    @Basic(optional = false)
    @Column(name = "uploaded_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date uploadedAt;

    /* ── Constructors ───────────────────────────────── */

    public FeedbackAttachment() {}

    /* ── Getters and Setters ────────────────────────── */

    public Integer getAttachmentId() { return attachmentId; }
    public void setAttachmentId(Integer attachmentId) { this.attachmentId = attachmentId; }

    public Feedback getFeedback() { return feedback; }
    public void setFeedback(Feedback feedback) { this.feedback = feedback; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public Date getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(Date uploadedAt) { this.uploadedAt = uploadedAt; }
}
