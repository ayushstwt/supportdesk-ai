package com.ayushstwt.supportdesk.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Token budgets for the knowledge base. All values are estimates, see the token estimator.
 *
 * @param maxStuffedTokens        most knowledge placed into one prompt
 * @param maxTotalTokensPerTenant most knowledge one tenant may store
 * @param maxEntryTokens          largest single entry
 */
@Validated
@ConfigurationProperties("supportdesk.knowledge")
public record KnowledgeProperties(
        @DefaultValue("3000") @Positive int maxStuffedTokens,
        @DefaultValue("20000") @Positive int maxTotalTokensPerTenant,
        @DefaultValue("1000") @Positive int maxEntryTokens
) {

    @AssertTrue(message = "max-entry-tokens must not exceed max-total-tokens-per-tenant")
    public boolean isEntryLimitWithinTenantLimit() {
        return maxEntryTokens <= maxTotalTokensPerTenant;
    }
}
