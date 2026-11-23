package dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.io.Serializable;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Cacheable;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

/**
 * Key-value system configuration setting.
 * Maps to the {@code system_config} table.
 */
@Entity
@Cacheable(false)
@Table(name = "system_config")
@Getter
@Setter
@NoArgsConstructor
public class SystemConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Column(name = "config_key")
    private String configKey;

    @Basic(optional = false)
    @Column(name = "config_value")
    private String configValue;

    @Basic(optional = false)
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt = new Date();

    public SystemConfig(String configKey) {
        this.configKey = configKey;
    }

    @Override
    public int hashCode() {
        return configKey != null ? configKey.hashCode() : 0;
    }

    @Override
    public boolean equals(Object object) {
        if (!(object instanceof SystemConfig)) {
            return false;
        }
        SystemConfig other = (SystemConfig) object;
        return !((this.configKey == null && other.configKey != null)
                || (this.configKey != null && !this.configKey.equals(other.configKey)));
    }

    @Override
    public String toString() {
        return "dto.SystemConfig[ configKey=" + configKey + " ]";
    }
}
