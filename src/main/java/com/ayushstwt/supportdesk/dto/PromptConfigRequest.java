package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.validation.ValidPromptTemplate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PromptConfigRequest(
        @Schema(example = "friendly and concise")
        @NotBlank @Size(max = 100) String tone,

        @Schema(example = "English")
        @NotBlank @Size(max = 50) String language,

        @Schema(example = "You support {businessName}. Be {tone}. Reply in {language}. {rules} {knowledge}",
                description = "Optional. Allowed variables: {businessName}, {tone}, {language}, {rules}, "
                        + "{knowledge} (once; appended when left out)")
        @Size(max = 4000) @ValidPromptTemplate String systemTemplate,

        @Schema(example = "Never promise refunds.")
        @Size(max = 4000) String rules
) {
}
