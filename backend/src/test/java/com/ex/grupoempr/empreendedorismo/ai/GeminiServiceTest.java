package com.ex.grupoempr.empreendedorismo.ai;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class GeminiServiceTest {
    private HttpServer server;
    private final AtomicInteger calls=new AtomicInteger();
    private String response="{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":[{\"text\":\"Explore o conceito com calma.\"}]}}]}";
    private int status=200;
    private String body,header;
    @BeforeEach void start() throws Exception {
        server=HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
        server.createContext("/generate",exchange->{calls.incrementAndGet();header=exchange.getRequestHeaders().getFirst("x-goog-api-key");body=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);byte[] bytes=response.getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();});server.start();
    }
    @AfterEach void stop() {server.stop(0);}
    private GeminiService service(String key,int minute) {return new GeminiService(key,"fixture-model",minute,10,URI.create("http://localhost:"+server.getAddress().getPort()+"/generate"),HttpClient.newHttpClient());}
    @Test void absentKeyUsesLocalWithoutNetwork() {
        var reply=service("",2).generate("actor","instruction","prompt","Apoio local.");
        assertEquals("local",reply.provider());assertEquals(0,calls.get());assertTrue(reply.notice().contains("não configurado"));
    }
    @Test void sendsHeaderAndBudgetAndParsesRealHttpResponse() {
        var reply=service("fixture-key",2).generate("actor","instruction","prompt","Apoio local.",180);
        assertEquals("gemini",reply.provider());assertEquals("Explore o conceito com calma.",reply.text());assertEquals("fixture-key",header);assertTrue(body.contains("\"maxOutputTokens\":180"));assertTrue(body.contains("systemInstruction"));
    }
    @Test void respectsLocalLimitAndQuotaCooldown() {
        var one=service("fixture-key",1);assertEquals("gemini",one.generate("actor","s","p","f").provider());assertEquals("local",one.generate("actor","s","p","f").provider());assertEquals(1,calls.get());
        status=429;var limited=service("fixture-key",8);assertEquals("local",limited.generate("other","s","p","f").provider());status=200;assertEquals("local",limited.generate("different","s","p","f").provider());assertEquals(2,calls.get());
    }
    @Test void malformedOrBlockedPayloadFallsBackWithoutExposingErrors() {
        response="not-json";assertEquals("local",service("fixture-key",2).generate("actor","s","p","Apoio local.").provider());
        response="{\"candidates\":[{\"finishReason\":\"SAFETY\"}]}";assertEquals("local",service("fixture-key",2).generate("actor","s","p","Apoio local.").provider());
    }
}
