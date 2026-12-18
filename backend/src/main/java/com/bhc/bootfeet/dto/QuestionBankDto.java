package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

public class QuestionBankDto {

    public record CreateBankRequest(
            @NotNull Long eventId,
            @NotBlank String title,
            String description
    ) {}

    public record QuestionRequest(
            @NotBlank String questionText,
            String questionType,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correctOption,
            String starterCode,
            String expectedOutput,
            @Min(1) Integer marks,
            @Min(0) Integer negativeMarks,
            String difficulty,
            String explanation
    ) {}

    public record OptionItem(String key, String text) {}

    public record QuestionItem(
            Long id,
            String questionText,
            String questionType,
            String difficulty,
            int marks,
            int negativeMarks,
            String correctOption,
            String starterCode,
            String expectedOutput,
            String explanation,
            List<OptionItem> options
    ) {}

    public record BankSummary(
            Long id,
            Long eventId,
            String eventTitle,
            String title,
            String description,
            String status,
            String adminNotes,
            boolean locked,
            long questionCount,
            String createdByUsername,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record UploadHistoryItem(
            Long id,
            String fileName,
            String fileType,
            int totalRows,
            int importedRows,
            int errorRows,
            LocalDateTime createdAt
    ) {}

    public record ApprovalHistoryItem(
            Long id,
            String actorUsername,
            String actorRole,
            String fromStatus,
            String toStatus,
            String remarks,
            LocalDateTime createdAt
    ) {}

    public record ImportRowError(int rowNumber, String message) {}

    public record ImportResult(
            boolean dryRun,
            int totalRows,
            int validRows,
            int importedRows,
            List<ImportRowError> errors
    ) {}

    public record ReviewRequest(String remarks) {}
}
