package com.hana.omniconnect.alert.application;

import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import com.hana.omniconnect.provider.ProviderCircuitOpenException;

public final class ProcessingFailurePolicy {

    public static final int MAX_CONTENT_ATTEMPTS = 5;
    public static final long INFRASTRUCTURE_RETRY_MINUTES = 10;

    private ProcessingFailurePolicy() {
    }

    public static boolean isInfrastructureFailure(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof ProviderCircuitOpenException || current instanceof RestClientException) {
                return true;
            }
            if (current instanceof ResponseStatusException responseException) {
                HttpStatusCode status = responseException.getStatusCode();
                if (status.is5xxServerError() || status.value() == 429) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
