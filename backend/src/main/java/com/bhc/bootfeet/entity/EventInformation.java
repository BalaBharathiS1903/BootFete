package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonInclude;

@Embeddable
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventInformation(
        @Column(name="info_head",columnDefinition="TEXT") @Size(max=3000) String head,
        @Column(name="info_eligibility",columnDefinition="TEXT") @Size(max=3000) String eligibility,
        @Column(name="info_rules",columnDefinition="TEXT") @Size(max=15000) String rules,
        @Column(name="info_evaluation",columnDefinition="TEXT") @Size(max=3000) String evaluation,
        @Column(name="info_submission",columnDefinition="TEXT") @Size(max=3000) String submission,
        @Column(name="info_contact",columnDefinition="TEXT") @Size(max=3000) String contact,
        @Column(name="info_instructions",columnDefinition="TEXT") @Size(max=3000) String instructions,
        @Column(name="info_category",columnDefinition="TEXT") @Size(max=3000) String category,
        @Column(name="info_documenturl",columnDefinition="TEXT") @Size(max=3000) String documentUrl,
        @Column(name="info_originalurl",columnDefinition="TEXT") @Size(max=3000) String originalUrl,
        @Column(name="info_review",columnDefinition="TEXT") @Size(max=3000) String review) {

    public EventInformation forPublic() {
        return new EventInformation(head, eligibility, rules, evaluation, submission, contact, instructions, category, documentUrl, null, null);
    }

    public EventInformation withOriginal(String url) {
        return new EventInformation(head, eligibility, rules, evaluation, submission, contact, instructions, category, documentUrl, url, review);
    }
}
