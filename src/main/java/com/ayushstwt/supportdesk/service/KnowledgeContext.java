package com.ayushstwt.supportdesk.service;

import java.util.List;

public record KnowledgeContext(String text, int tokensUsed, List<String> usedTitles, List<String> droppedTitles) {

    public int usedCount() {
        return usedTitles.size();
    }

    public boolean truncated() {
        return !droppedTitles.isEmpty();
    }

    // Keeps the knowledge text out of logs
    @Override
    public String toString() {
        return "KnowledgeContext[tokensUsed=" + tokensUsed + ", used=" + usedCount()
                + ", dropped=" + droppedTitles.size() + "]";
    }
}
