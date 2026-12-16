package com.ayushstwt.supportdesk.service;

public record SystemPrompt(String text, KnowledgeContext knowledge) {

    // Keeps the prompt, which contains the knowledge text, out of logs
    @Override
    public String toString() {
        return "SystemPrompt[knowledge=" + knowledge + "]";
    }
}
