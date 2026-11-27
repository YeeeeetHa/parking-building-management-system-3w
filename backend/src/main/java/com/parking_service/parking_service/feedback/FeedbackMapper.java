package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.common.web.ApiResponses;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface FeedbackMapper {

    @Mapping(target = "feedbackId", source = "entity.caseId")
    @Mapping(target = "customerName", expression = "java(ApiResponses.str(entity.getCustomerDisplayName()))")
    @Mapping(target = "email", expression = "java(ApiResponses.str(entity.getCustomerDisplayEmail()))")
    @Mapping(target = "feedbackType", expression = "java(ApiResponses.str(entity.getCaseType()))")
    @Mapping(target = "content", expression = "java(ApiResponses.str(entity.getContent()))")
    @Mapping(target = "status", expression = "java(ApiResponses.str(entity.getStatus()))")
    @Mapping(target = "handledBy", expression = "java(entity.getHandledByAccount() == null ? \"\" : ApiResponses.str(entity.getHandledByAccount().getName()))")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtDirDate(entity.getCreatedAt() != null ? entity.getCreatedAt() : entity.getUpdatedAt()))")
    @Mapping(target = "submittedAt", expression = "java(ApiResponses.fmtDirDate(entity.getCreatedAt() != null ? entity.getCreatedAt() : entity.getUpdatedAt()))")
    @Mapping(target = "resolvedAt", expression = "java(ApiResponses.fmtDirDate(entity.getResolvedAt()))")
    @Mapping(target = "updatedAt", expression = "java(ApiResponses.fmtDirDate(entity.getUpdatedAt()))")
    @Mapping(target = "staffNote", expression = "java(ApiResponses.str(entity.getStaffNote()))")
    @Mapping(target = "attachments", source = "attachments")
    FeedbackItemDto toItemDto(SupportCase entity, List<AttachmentDto> attachments);

    @Mapping(target = "fileName", expression = "java(ApiResponses.str(att.getFileName()))")
    @Mapping(target = "filePath", expression = "java(ApiResponses.str(att.getFilePath()))")
    @Mapping(target = "fileType", expression = "java(ApiResponses.str(att.getFileType()))")
    @Mapping(target = "fileSize", source = "fileSizeBytes")
    AttachmentDto toAttachmentDto(CaseAttachment att);

    record AttachmentDto(
            Integer attachmentId,
            String fileName,
            String filePath,
            String fileType,
            Integer fileSize) {
    }

    record FeedbackItemDto(
            Integer feedbackId,
            String customerName,
            String email,
            String feedbackType,
            String content,
            String status,
            String handledBy,
            String createdAt,
            String submittedAt,
            String resolvedAt,
            String updatedAt,
            String staffNote,
            List<AttachmentDto> attachments) {
    }
}
