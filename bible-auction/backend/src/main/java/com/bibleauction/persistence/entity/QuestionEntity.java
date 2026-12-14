package com.bibleauction.persistence.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "question")
public class QuestionEntity {
    @Id
    private String id;
    @Column(nullable = false)
    private String category;
    @Column(nullable = false)
    private String difficulty;
    @Column(nullable = false)
    private String text;
    @Column(nullable = false)
    private String answer;
    /** Alternatives separated by '|'. */
    @Column(name = "accepted_answers", nullable = false)
    private String acceptedAnswers;
    @Column(nullable = false)
    private String explanation;
    @Column(name = "scripture_ref", nullable = false)
    private String scriptureRef;
    private String hint;
    @Column(nullable = false)
    private boolean active = true;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QuestionEntity() {
    }

    public QuestionEntity(String id) {
        this.id = id;
    }

    public void update(String category, String difficulty, String text, String answer, String acceptedAnswers,
                       String explanation, String scriptureRef, String hint, boolean active, Instant updatedAt) {
        this.category = category;
        this.difficulty = difficulty;
        this.text = text;
        this.answer = answer;
        this.acceptedAnswers = acceptedAnswers;
        this.explanation = explanation;
        this.scriptureRef = scriptureRef;
        this.hint = hint;
        this.active = active;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public String getCategory() { return category; }
    public String getDifficulty() { return difficulty; }
    public String getText() { return text; }
    public String getAnswer() { return answer; }
    public String getAcceptedAnswers() { return acceptedAnswers; }
    public String getExplanation() { return explanation; }
    public String getScriptureRef() { return scriptureRef; }
    public String getHint() { return hint; }
    public boolean isActive() { return active; }
}
