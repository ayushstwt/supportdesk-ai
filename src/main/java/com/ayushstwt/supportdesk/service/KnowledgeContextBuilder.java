package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.config.KnowledgeProperties;
import com.ayushstwt.supportdesk.entity.KnowledgeEntry;
import com.ayushstwt.supportdesk.repository.KnowledgeEntryRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Selects the knowledge that goes into a tenant's prompt. */
@Component
@RequiredArgsConstructor
public class KnowledgeContextBuilder {

    public static final String CACHE = "knowledgeContext";

    // Runs of angle brackets are shortened so that entry text cannot imitate the prompt delimiters
    private static final Pattern LONG_OPENING = Pattern.compile("<{3,}");
    private static final Pattern LONG_CLOSING = Pattern.compile(">{3,}");

    private static final Comparator<KnowledgeEntry> STUFFING_ORDER = Comparator
            .comparingInt(KnowledgeEntry::getPriority).reversed()
            .thenComparing(KnowledgeEntry::getUpdatedOn, Comparator.reverseOrder())
            .thenComparing(KnowledgeEntry::getId, Comparator.reverseOrder());

    private final KnowledgeEntryRepository repository;
    private final TokenEstimator tokenEstimator;
    private final KnowledgeProperties properties;

    /** The text of one entry exactly as it appears in the prompt. */
    static String format(String title, String content) {
        String block = "### " + title + "\n" + content.strip() + "\n\n";
        return LONG_CLOSING.matcher(LONG_OPENING.matcher(block).replaceAll("<<")).replaceAll(">>");
    }

    // sync makes an eviction wait for a load in progress, so old data cannot be cached after it
    @Cacheable(cacheNames = CACHE, key = "#tenantId", sync = true)
    public KnowledgeContext build(Long tenantId) {
        StringBuilder text = new StringBuilder();
        List<String> used = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        int tokens = 0;
        for (KnowledgeEntry entry : repository.findByTenantIdAndActiveTrue(tenantId).stream()
                .sorted(STUFFING_ORDER).toList()) {
            String block = format(entry.getTitle(), entry.getContent());
            int blockTokens = tokenEstimator.estimate(block);
            // An entry that does not fit is skipped whole; smaller ones after it may still fit
            if (tokens + blockTokens > properties.maxStuffedTokens()) {
                dropped.add(entry.getTitle());
                continue;
            }
            text.append(block);
            tokens += blockTokens;
            used.add(entry.getTitle());
        }
        return new KnowledgeContext(text.toString().stripTrailing(), tokens, List.copyOf(used),
                List.copyOf(dropped));
    }

    // Runs after commit, so a concurrent read cannot cache the previous state again
    @TransactionalEventListener
    @CacheEvict(cacheNames = CACHE, key = "#event.tenantId()")
    public void onKnowledgeChanged(KnowledgeChangedEvent event) {
        // The annotation does the work
    }
}
