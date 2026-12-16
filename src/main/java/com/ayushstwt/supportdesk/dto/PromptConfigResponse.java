package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PromptConfigResponse(
        @Schema(example = "1") Long tenantId,
        @Schema(example = "friendly and concise") String tone,
        @Schema(example = "English") String language,
        @Schema(example = "You support {businessName}. Be {tone}. Reply in {language}. {rules}") String systemTemplate,
        @Schema(example = "Never promise refunds.") String rules,
        @Schema(example = "true", description = "false when the tenant has no saved configuration") boolean customized
) {
}
