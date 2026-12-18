package com.example.emi.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    private MockHttpServletResponse run(String headerValue) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/emi/plans/1/schedule");
        if (headerValue != null) {
            request.addHeader(CorrelationIdFilter.HEADER, headerValue);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void generatesIdWhenMissing() throws Exception {
        String id = run(null).getHeader(CorrelationIdFilter.HEADER);
        assertNotNull(id);
        assertEquals(36, id.length());                    // UUID
    }

    @Test
    void echoesSafeIdFromCaller() throws Exception {
        assertEquals("req-123.abc", run("req-123.abc").getHeader(CorrelationIdFilter.HEADER));
    }

    @Test
    void replacesUnsafeIdToPreventLogInjection() throws Exception {
        String id = run("bad id\nFAKE LOG LINE").getHeader(CorrelationIdFilter.HEADER);
        assertNotEquals("bad id\nFAKE LOG LINE", id);
        assertEquals(36, id.length());
    }
}
