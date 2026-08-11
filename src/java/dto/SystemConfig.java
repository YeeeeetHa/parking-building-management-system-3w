/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dto;

import java.io.Serializable;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;

import javax.persistence.Cacheable;

/**
 *
 * @author Walter Otter
 */
@Entity
@Cacheable(false)
@Table(name = "SystemConfig")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "SystemConfig.findAll", query = "SELECT s FROM SystemConfig s"),
    @NamedQuery(name = "SystemConfig.findByConfigKey", query = "SELECT s FROM SystemConfig s WHERE s.configKey = :configKey"),
    @NamedQuery(name = "SystemConfig.findByConfigValue", query = "SELECT s FROM SystemConfig s WHERE s.configValue = :configValue"),
    @NamedQuery(name = "SystemConfig.findByUpdatedAt", query = "SELECT s FROM SystemConfig s WHERE s.updatedAt = :updatedAt")})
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
    private Date updatedAt;

    public SystemConfig() {
    }

    public SystemConfig(String configKey) {
        this.configKey = configKey;
    }

    public SystemConfig(String configKey, String configValue, Date updatedAt) {
        this.configKey = configKey;
        this.configValue = configValue;
        this.updatedAt = updatedAt;
    }

    public String getConfigKey() {
        return configKey;
    }

    public void setConfigKey(String configKey) {
        this.configKey = configKey;
    }

    public String getConfigValue() {
        return configValue;
    }

    public void setConfigValue(String configValue) {
        this.configValue = configValue;
    }

    public Date getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (configKey != null ? configKey.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof SystemConfig)) {
            return false;
        }
        SystemConfig other = (SystemConfig) object;
        if ((this.configKey == null && other.configKey != null) || (this.configKey != null && !this.configKey.equals(other.configKey))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "dto.SystemConfig[ configKey=" + configKey + " ]";
    }
    
}
