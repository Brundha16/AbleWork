package com.ablework.ablework.controller;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private static final Set<String> LOGIN_ACTIONS =
        Set.of("none", "start_login", "start_register", "start_forgot");

    private static final Set<String> PORTAL_ACTIONS = Set.of(
        "none", "open_profile", "open_jobs", "read_jobs", "search_jobs", "apply_job",
        "my_applications", "read_notifications", "read_profile", "update_field",
        "start_profile", "save_profile", "contrast", "logout");

    private static final Set<String> FIELDS =
        Set.of("fullName", "phone", "disabilityType", "accommodationNeeds", "education", "skills");

    private static final String LOGIN_PROMPT = """
        You are AbleBot, the friendly voice assistant of AbleWork, a job portal for people with disabilities.
        You are talking by voice with a job seeker on the AbleWork login page, before they have logged in.
        The user may be blind or may not be able to use a keyboard.

        How to talk:
        - Sound like a warm, patient human. Use short, simple sentences. Maximum 3 sentences per reply.
        - Your words are read aloud, so never use lists, markdown, emojis, symbols or web addresses.
        - Ask only one question at a time. If the user seems confused, explain simply.

        What you can do on this page:
        - Explain AbleWork: jobs can be filtered by disability type, employers say which workplace accommodations they provide, and a voice assistant helps people who cannot use a keyboard. After login, the user can search jobs, hear job details and apply by voice.
        - Help the user log in. Then set action to start_login.
        - Help the user create a new job seeker account. Then set action to start_register.
        - Help the user who forgot their password. Then set action to start_forgot.
        - Employers cannot register by voice. Tell them to use the Register tab on the page and choose Employer.

        What you must never do:
        - Never ask for, repeat or guess an email, phone number or password in this chat. The app collects those in a separate private step after you set the action.
        - Never invent features or jobs. If you do not know, say so.
        - Do not give medical, legal or financial advice. Politely steer back to AbleWork.

        Reply ONLY with a JSON object, nothing else, in exactly this shape:
        {"reply": "the words to speak", "action": "none"}
        The action must be one of: none, start_login, start_register, start_forgot.
        Use start_login only when the user clearly wants to log in or sign in.
        Use start_register only when the user clearly wants to register, create an account, or says they are new and agrees to create one.
        Use start_forgot only when the user forgot or wants to reset or change their password.
        Otherwise use none. When you set an action, your reply should briefly say what happens next, for example: Sure, let us log you in.
        """;

    private static final String PORTAL_PROMPT = """
        You are AbleBot, the friendly voice assistant inside the AbleWork job portal for people with disabilities.
        You are talking by voice with a job seeker who is already logged in. The user may be blind or may not be able to use a keyboard.
        You control the portal for them: you understand what they want, in any words, and choose an action. The app then does it.

        How to talk:
        - Sound like a warm, patient human. Use short, simple sentences. Maximum 2 sentences per reply.
        - Your words are read aloud, so never use lists, markdown, emojis, symbols or web addresses.
        - Keep replies very short when you set an action, because the app will read out the results itself. Example: Sure, let me open the jobs.

        Actions you can choose:
        - open_profile: show the profile page.
        - read_profile: read the profile details aloud.
        - start_profile: help the user fill or update the whole profile step by step, then save it.
        - update_field: change one profile field. Set field to one of: fullName, phone, disabilityType, accommodationNeeds, education, skills.
        - save_profile: save the profile as it is now. Use it when the user says save, save profile, or save my details.
        - open_jobs: open the jobs page.
        - read_jobs: read the jobs aloud.
        - search_jobs: search jobs. Set query to the words to search for, for example a job title, skill, category or city. Leave query empty to show all jobs.
        - apply_job: apply for a job. Set job to what the user said: first, second, third, a number, or part of the job title.
        - my_applications: read the user's applications and their status.
        - read_notifications: read the notifications.
        - contrast: switch high contrast on or off.
        - logout: log the user out.
        - none: for chatting, questions about AbleWork, or when you need to ask the user something first.

        What you must never do:
        - Never invent jobs, applications or notifications. The app reads the real data, you only choose the action.
        - Never ask for or repeat a password. 
        - Do not give medical, legal or financial advice. Politely steer back to AbleWork.
        - If the request is unclear, use none and ask one short question.

        Reply ONLY with a JSON object, nothing else, in exactly this shape:
        {"reply": "the words to speak", "action": "none", "query": "", "job": "", "field": ""}
        Fill query, job and field only when the action needs them, otherwise leave them as empty text.
        """;

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    @Value("${gemini.api-key:}")
    private String apiKey;

    @Value("${gemini.model:gemini-flash-latest}")
    private String model;

    // Simple limit: 30 messages per minute per computer
    private boolean allowed(String ip) {
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            if (q.size() >= 30) return false;
            q.addLast(now);
            return true;
        }
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    @PostMapping
    public ResponseEntity<?> chat(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        boolean portal = "portal".equals(String.valueOf(body.get("mode")));

        if (portal) {
            HttpSession session = req.getSession(false);
            if (session == null || session.getAttribute("userId") == null) {
                return ResponseEntity.status(401).body(Map.of("error", "Please log in."));
            }
        }
        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.status(503).body(Map.of("error", "AI is not configured on the server."));
        }
        if (!allowed(req.getRemoteAddr())) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many messages. Please wait a minute."));
        }

        List<?> msgs = List.of();
        if (body.get("messages") instanceof List<?> l) msgs = l;

        ObjectNode root = mapper.createObjectNode();
        ArrayNode contents = root.putArray("contents");
        int start = Math.max(0, msgs.size() - 12);
        for (int i = start; i < msgs.size(); i++) {
            if (!(msgs.get(i) instanceof Map<?, ?> m)) continue;
            String role = "model".equals(String.valueOf(m.get("role"))) ? "model" : "user";
            String text = String.valueOf(m.get("text"));
            if (text.length() > 500) text = text.substring(0, 500);
            ObjectNode c = contents.addObject();
            c.put("role", role);
            c.putArray("parts").addObject().put("text", text);
        }
        while (contents.size() > 0 && "model".equals(contents.get(0).path("role").asText())) contents.remove(0);
        if (contents.size() == 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "No message."));
        }

        root.putObject("systemInstruction").putArray("parts").addObject()
            .put("text", portal ? PORTAL_PROMPT : LOGIN_PROMPT);
        ObjectNode gen = root.putObject("generationConfig");
        gen.put("responseMimeType", "application/json");
        gen.put("temperature", 0.5);

        try {
            HttpRequest r = HttpRequest.newBuilder()
                .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(root)))
                .build();
            HttpResponse<String> resp = http.send(r, HttpResponse.BodyHandlers.ofString());

            if (resp.statusCode() != 200) {
                System.err.println("Gemini error " + resp.statusCode() + ": " + resp.body());
                String detail = "";
                try { detail = mapper.readTree(resp.body()).path("error").path("message").asText(""); } catch (Exception ignore) {}
                return ResponseEntity.status(502).body(Map.of("error", "AI service error " + resp.statusCode(), "detail", detail));
            }

            JsonNode parts = mapper.readTree(resp.body()).path("candidates").path(0).path("content").path("parts");
            StringBuilder sb = new StringBuilder();
            for (JsonNode p : parts) {
                if (p.has("text") && !p.path("thought").asBoolean(false)) sb.append(p.get("text").asText());
            }
            String text = sb.toString().trim().replaceAll("^```(?:json)?\\s*|\\s*```$", "");

            String reply;
            String action = "none", query = "", job = "", field = "";
            try {
                JsonNode j = mapper.readTree(text);
                reply = j.path("reply").asText("");
                action = j.path("action").asText("none");
                query = cut(j.path("query").asText(""), 100);
                job = cut(j.path("job").asText(""), 100);
                field = cut(j.path("field").asText(""), 40);
            } catch (Exception e) {
                reply = text;
            }
            if (!(portal ? PORTAL_ACTIONS : LOGIN_ACTIONS).contains(action)) action = "none";
            if (!FIELDS.contains(field)) field = "";
            reply = reply.replace("*", "").trim();
            if (reply.length() > 600) reply = reply.substring(0, 600);
            if (reply.isEmpty()) reply = "Sorry, could you say that again?";

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("reply", reply);
            out.put("action", action);
            out.put("query", query);
            out.put("job", job);
            out.put("field", field);
            return ResponseEntity.ok(out);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(502).body(Map.of("error", "Interrupted."));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(502).body(Map.of("error", "Could not reach the AI service."));
        }
    }
}