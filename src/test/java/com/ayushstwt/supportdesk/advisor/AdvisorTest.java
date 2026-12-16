package com.ayushstwt.supportdesk.advisor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ayushstwt.supportdesk.config.GuardrailProperties;
import com.ayushstwt.supportdesk.config.PiiProperties;
import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.entity.AuditOutcome;
import com.ayushstwt.supportdesk.exception.ServiceException;
import com.ayushstwt.supportdesk.exception.UsageLimitException;
import com.ayushstwt.supportdesk.pii.PiiMasker;
import com.ayushstwt.supportdesk.service.AuditService;
import com.ayushstwt.supportdesk.service.SimpleTokenEstimator;
import com.ayushstwt.supportdesk.service.UsageService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

class AdvisorTest {

    private final CallAdvisorChain chain = mock(CallAdvisorChain.class);
    private final AiCall call = AiCall.stateless(1L);

    @BeforeEach
    void replyFromTheModel() {
        when(chain.nextCall(any())).thenReturn(reply("Noted."));
    }

    @Test
    void guardrailStopsAMatchingMessageEvenWhenItIsDisguised() {
        GuardrailAdvisor guardrail = new GuardrailAdvisor(new GuardrailProperties(true,
                List.of(new GuardrailProperties.Rule("test", "open sesame"))));

        assertThatThrownBy(() -> guardrail.adviseCall(request("OPEN\u200B   \nSesame"), chain))
                .isInstanceOfSatisfying(ServiceException.class,
                        e -> assertThat(e.getErrorMessage()).isEqualTo(ErrorMessages.E007));
        verifyNoInteractions(chain);

        guardrail.adviseCall(request("open the door"), chain);
        verify(chain).nextCall(any());
    }

    @Test
    void piiAdvisorMasksOnlyTheUserMessage() {
        PiiMaskingAdvisor advisor = new PiiMaskingAdvisor(
                new PiiMasker(new PiiProperties(true, true, true, true, true, true)));

        advisor.adviseCall(request("write to riya@example.com"), chain);

        ArgumentCaptor<ChatClientRequest> sent = ArgumentCaptor.forClass(ChatClientRequest.class);
        verify(chain).nextCall(sent.capture());
        assertThat(sent.getValue().prompt().getUserMessage().getText()).isEqualTo("write to [EMAIL]");
        assertThat(sent.getValue().prompt().getSystemMessage().getText()).isEqualTo("Mail help@acme.com");
        assertThat(call.getPiiMaskedCount()).isEqualTo(1);
    }

    @Test
    void usageAdvisorDoesNotCallTheModelOverTheLimit() {
        UsageService usage = mock(UsageService.class);
        doThrow(new UsageLimitException(60)).when(usage).requireWithinLimit(1L);

        assertThatThrownBy(() -> new UsageAdvisor(usage, new SimpleTokenEstimator())
                .adviseCall(request("hi"), chain)).isInstanceOf(UsageLimitException.class);

        verifyNoInteractions(chain);
        verify(usage, never()).record(anyLong(), org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void usageAdvisorEstimatesWhenTheProviderSendsNoUsage() {
        UsageService usage = mock(UsageService.class);
        SimpleTokenEstimator estimator = new SimpleTokenEstimator();
        call.setEstimatedPromptTokens(40);

        new UsageAdvisor(usage, estimator).adviseCall(request("hi"), chain);

        verify(usage).record(1L, 40, estimator.estimate("Noted."));
    }

    @Test
    void usageAdvisorCountsAFailedCallAndKeepsItsError() {
        UsageService usage = mock(UsageService.class);
        IllegalStateException failure = new IllegalStateException("down");
        when(chain.nextCall(any())).thenThrow(failure);

        assertThatThrownBy(() -> new UsageAdvisor(usage, new SimpleTokenEstimator())
                .adviseCall(request("hi"), chain)).isSameAs(failure);

        verify(usage).record(1L, 0, 0);
    }

    @Test
    void auditAdvisorRecordsTheOutcomeAndNeverFailsTheCall() {
        AuditService audit = mock(AuditService.class);
        AuditAdvisor advisor = new AuditAdvisor(audit);

        advisor.adviseCall(request("hi"), chain);
        verify(audit).record(eq(call), eq(AuditOutcome.SUCCESS), isNull(), anyLong());

        doThrow(new IllegalStateException("database down")).when(audit).record(any(), any(), any(), anyLong());
        assertThat(advisor.adviseCall(request("hi"), chain).chatResponse()).isNotNull();
    }

    private ChatClientRequest request(String message) {
        return ChatClientRequest.builder()
                .prompt(new Prompt(List.of(new SystemMessage("Mail help@acme.com"), new UserMessage(message))))
                .context(Map.of(AiCall.CONTEXT_KEY, call))
                .build();
    }

    private static ChatClientResponse reply(String text) {
        return ChatClientResponse.builder()
                .chatResponse(new ChatResponse(List.of(new Generation(new AssistantMessage(text)))))
                .build();
    }
}
