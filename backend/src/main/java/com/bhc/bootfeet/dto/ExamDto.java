package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ExamDto {

    public record CreateTestRequest(
            @NotNull Long eventId,
            Long questionBankId,
            @NotBlank String title,
            String description,
            String testMode,
            @Min(1) Integer durationMinutes,
            @Min(0) Integer passingMarks,
            @Min(1) Integer maxViolations,
            Boolean active,
            Boolean proctoringEnabled,
            LocalDate examDate,
            LocalDateTime scheduledStartAt,
            @Min(1) Integer capacity
    ) {}

    public enum Decision { CONFIRM, REASSIGN, RESTORE }
    public record ReviewRequest(@NotNull Decision decision,
            @NotBlank @jakarta.validation.constraints.Size(max=1500) String explanation, Long destinationId) {}

    public record ScheduleTestRequest(
            @NotNull LocalDate examDate,
            @NotNull LocalDateTime scheduledStartAt,
            @Min(1) Integer durationMinutes
    ) {}

    public record TestSummary(
            Long id,
            Long eventId,
            String eventTitle,
            Long questionBankId,
            String questionBankTitle,
            String questionBankStatus,
            String title,
            String description,
            String testMode,
            String status,
            int durationMinutes,
            int totalMarks,
            int passingMarks,
            int maxViolations,
            boolean active,
            boolean proctoringEnabled,
            boolean resultsPublished,
            LocalDate examDate,
            LocalDateTime scheduledStartAt,
            LocalDateTime actualStartAt,
            LocalDateTime endedAt,
            int questionCount,
            long registeredCount,
            long eligibleCount,
            long attendingCount,
            Integer capacity,
            LocalDateTime createdAt
    ) {}

    public record StudentQuestion(
            Long id,
            int order,
            String questionText,
            String questionType,
            String difficulty,
            int marks,
            String starterCode,
            List<QuestionBankDto.OptionItem> options
    ) {}

    public record AttemptSession(
            Long attemptId,
            Long testId,
            String testTitle,
            String eventTitle,
            String testMode,
            String testStatus,
            String status,
            int durationMinutes,
            int maxViolations,
            int violationCount,
            boolean proctoringEnabled,
            LocalDateTime startedAt,
            LocalDateTime expiresAt,
            long remainingSeconds,
            Map<Long, String> savedAnswers,
            Map<Long, String> savedAnswerTexts,
            List<StudentQuestion> questions
    ) {}

    public record SaveAnswerRequest(
            @NotNull Long questionId,
            String selectedOption,
            String answerText
    ) {}

    public record ViolationRequest(
            @NotBlank @jakarta.validation.constraints.Size(max=40) String violationType,
            @jakarta.validation.constraints.Size(max=255) String details
    ) {}

    public record ManualAnswer(Long questionId, String prompt, String response, int marks) {}
    public record GradeRequest(@jakarta.validation.constraints.NotNull Boolean correct) {}

    public record ResultItem(
            boolean pendingReview,
            java.util.List<ManualAnswer> pendingAnswers,
            Long id,
            Long attemptId,
            Long testId,
            String testTitle,
            String eventTitle,
            String testMode,
            String studentName,
            String registerNo,
            Integer score,
            int totalMarks,
            Integer correctCount,
            Integer wrongCount,
            Integer unansweredCount,
            Boolean passed,
            boolean resultsPublished,
            String attemptStatus,
            int violationCount,
            LocalDateTime createdAt
    ) {}
}
