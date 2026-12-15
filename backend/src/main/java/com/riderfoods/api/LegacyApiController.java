package com.riderfoods.api;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpPrincipal;
import com.sun.net.httpserver.HttpContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.Principal;
import java.util.Enumeration;
import java.io.UncheckedIOException;

@RestController
public class LegacyApiController {
    private final com.riderfoods.api.ApiRouter apiRouter;

    public LegacyApiController(com.riderfoods.api.ApiRouter apiRouter) {
        this.apiRouter = apiRouter;
    }

    @RequestMapping("/api/**")
    public void dispatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        apiRouter.handle(new ServletHttpExchange(request, response));
    }

    private static final class ServletHttpExchange extends HttpExchange {
        private final HttpServletRequest request;
        private final HttpServletResponse response;
        private final Headers requestHeaders = new Headers();
        private final Headers responseHeaders = new Headers();
        private InputStream requestBody;
        private OutputStream responseBody;
        private int responseCode = -1;

        private ServletHttpExchange(HttpServletRequest request, HttpServletResponse response) {
            this.request = request;
            this.response = response;
            Enumeration<String> names = request.getHeaderNames();
            while (names != null && names.hasMoreElements()) {
                String name = names.nextElement();
                Enumeration<String> values = request.getHeaders(name);
                while (values.hasMoreElements()) requestHeaders.add(name, values.nextElement());
            }
        }

        @Override public Headers getRequestHeaders() { return requestHeaders; }
        @Override public Headers getResponseHeaders() { return responseHeaders; }

        @Override
        public URI getRequestURI() {
            String query = request.getQueryString();
            return URI.create(request.getRequestURI() + (query == null ? "" : "?" + query));
        }

        @Override public String getRequestMethod() { return request.getMethod(); }
        @Override public HttpContext getHttpContext() { return null; }

        @Override
        public void close() {
            try {
                response.flushBuffer();
            } catch (IOException exception) {
                throw new UncheckedIOException("Could not flush the API response.", exception);
            }
        }

        @Override public InputStream getRequestBody() {
            if (requestBody == null) {
                try {
                    requestBody = request.getInputStream();
                } catch (IOException exception) {
                    throw new IllegalStateException("Could not read the API request body.", exception);
                }
            }
            return requestBody;
        }

        @Override public OutputStream getResponseBody() {
            if (responseBody == null) {
                try {
                    responseBody = response.getOutputStream();
                } catch (IOException exception) {
                    throw new IllegalStateException("Could not write the API response.", exception);
                }
            }
            return responseBody;
        }

        @Override
        public void sendResponseHeaders(int code, long responseLength) throws IOException {
            responseCode = code;
            response.setStatus(code);
            responseHeaders.forEach((name, values) -> values.forEach(value -> response.addHeader(name, value)));
            if (responseLength > 0) response.setContentLengthLong(responseLength);
        }

        @Override public InetSocketAddress getRemoteAddress() {
            return new InetSocketAddress(request.getRemoteAddr(), request.getRemotePort());
        }
        @Override public int getResponseCode() { return responseCode; }
        @Override public InetSocketAddress getLocalAddress() {
            return new InetSocketAddress(request.getLocalAddr(), request.getLocalPort());
        }
        @Override public String getProtocol() { return request.getProtocol(); }
        @Override public Object getAttribute(String name) { return request.getAttribute(name); }
        @Override public void setAttribute(String name, Object value) { request.setAttribute(name, value); }

        @Override
        public void setStreams(InputStream input, OutputStream output) {
            requestBody = input;
            responseBody = output;
        }

        @Override
        public HttpPrincipal getPrincipal() {
            Principal principal = request.getUserPrincipal();
            return principal == null ? null : new HttpPrincipal(principal.getName(), "RiderFoods");
        }
    }
}
