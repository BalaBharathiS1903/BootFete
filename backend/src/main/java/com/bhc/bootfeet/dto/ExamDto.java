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
            @NotNull Long questionBankId,
            @NotBlank String title,
            String description,
            String testMode,
            @Min(1) Integer durationMinutes,
            @Min(0) Integer passingMarks,
            @Min(1) Integer maxViolations,
            Boolean active,
            Boolean proctoringEnabled,
            LocalDate examDate,
            LocalDateTime scheduledStartAt
    ) {}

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
            LocalDateTime createdAt
    ) {}

    public record StudentQuestion(
            Long id,
            int order,
            String questionText,
            String difficulty,
            int marks,
            List<QuestionBankDto.OptionItem> options
    ) {}

    public record AttemptSession(
            Long attemptId,
            Long testId,
            String testTitle,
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
            List<StudentQuestion> questions
    ) {}

    public record SaveAnswerRequest(
            @NotNull Long questionId,
            @NotBlank String selectedOption
    ) {}

    public record ViolationRequest(
            @NotBlank String violationType,
            String details
    ) {}

    public record ResultItem(
            Long id,
            Long attemptId,
            Long testId,
            String testTitle,
            String eventTitle,
            String testMode,
            String studentName,
            String registerNo,
            int score,
            int totalMarks,
            int correctCount,
            int wrongCount,
            int unansweredCount,
            boolean passed,
            String attemptStatus,
            int violationCount,
            LocalDateTime createdAt,
            boolean resultsPublished
    ) {}
}
