package com.bhc.bootfeet.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "test_questions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_test_question", columnNames = {"test_id", "question_id"})
    }
)
public class TestQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private ExamTest test;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "question_order", nullable = false)
    private int questionOrder = 1;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ExamTest getTest() { return test; }
    public void setTest(ExamTest test) { this.test = test; }

    public Question getQuestion() { return question; }
    public void setQuestion(Question question) { this.question = question; }

    public int getQuestionOrder() { return questionOrder; }
    public void setQuestionOrder(int questionOrder) { this.questionOrder = questionOrder; }
}
