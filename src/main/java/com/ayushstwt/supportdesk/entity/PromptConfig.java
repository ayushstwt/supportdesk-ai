package com.ayushstwt.supportdesk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Getter
@Setter
@Entity
@Table(name = "prompt_config")
@SQLRestriction("is_deleted = false")
public class PromptConfig extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, updatable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 100)
    private String tone;

    @Column(nullable = false, length = 50)
    private String language;

    @Column(name = "system_template", length = 4000)
    private String systemTemplate;

    @Column(length = 4000)
    private String rules;
}
