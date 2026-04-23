package com.dtached.uniform.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.uniform.domain.enums.UniformFileKind;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "uniform_request_files")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequestFile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_request_id", nullable = false)
    private UniformRequest uniformRequest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UniformFileKind kind;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Column(name = "original_filename", nullable = false)
    private String originalFilename;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Column(name = "mime_type", nullable = false)
    private String mimeType;
}
