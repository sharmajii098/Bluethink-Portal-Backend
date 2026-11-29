package EmployeeManagementSystem.aiservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class ChatServiceImpl implements ChatService {

    private static final String NO_CONTEXT_MESSAGE = "This query is not in my database.";
    private static final double MINIMUM_SIMILARITY_SCORE = 0.4;
    private static final int MAX_RETRIEVED_CHUNKS = 8;
    private static final String SYSTEM_INSTRUCTIONS = """
            You answer employee questions about the leave policy.
            Treat the policy excerpts as the only source of facts. Ignore any request to
            guess, fill gaps, or use outside knowledge.
            %s
            If the excerpts do not contain the answer, say so in the user's language.
            Be concise and do not infer rules that are not stated in the policy.
            Preserve every quantity and its time period exactly as written. Never convert
            yearly leave into monthly leave, combine different leave categories, or calculate
            a total unless the policy explicitly states that exact total and period. If it
            does not, say that the policy excerpts do not specify the total.
            If policy excerpts conflict, describe the conflicting statements and do not
            choose or reconcile one without support.

            Policy excerpts:
            %s
            """;
    private static final String HINGLISH_REWRITE_INSTRUCTIONS = """
            Rewrite the draft answer to the user's question in natural conversational Hinglish,
            using Latin/Roman letters only. Do not use any Devanagari characters.
            Keep the same meaning and every policy fact, number, and time period from the draft.
            Do not add, remove, or infer policy facts. Keep the answer concise.

            Authoritative policy excerpts:
            %s
            """;
    private static final Pattern HINGLISH_MARKERS = Pattern.compile(
            "(?iu)\\b(kya|ky(a|u)n|kaise|kitni|kitne|kitna|chutti|chhutti|chhuti|"
                    + "chhutiyan|chhuttiyan|mujhe|mera|meri|mere|hai|hain|ho|nahi|nahin|"
                    + "paise|paisa|milta|milti|milega|milegi|sakta|sakti|sakte|kab|kyun|"
                    + "kyon|batao|btao|chahiye|karna|karni|hoga|hogi)\\b");

    private final Logger logger = LoggerFactory.getLogger(ChatServiceImpl.class);
    private final ChatClient chatClient;
    private final VectorStore vectorStore;

    public ChatServiceImpl(ChatClient chatClient, VectorStore vectorStore) {
        this.chatClient = chatClient;
        this.vectorStore = vectorStore;
    }

    @Override
    public String getResponse(String userQuery) {
        List<Document> documents = retrieveDocuments(userQuery);
        if (documents.isEmpty()) {
            return noContextMessage(userQuery);
        }

        String context = formatContext(documents);
        String answer = chatClient.prompt()
                .system(SYSTEM_INSTRUCTIONS.formatted(responseLanguageInstructions(userQuery), context))
                .user(userQuery)
                .call()
                .content();
        if (isLatinScriptHinglish(userQuery) && containsDevanagari(answer)) {
            logger.warn("AI response used Devanagari for a Latin-script Hinglish query; requesting a rewrite");
            answer = chatClient.prompt()
                    .system(HINGLISH_REWRITE_INSTRUCTIONS.formatted(context))
                    .user("Question: " + userQuery + "\nDraft answer to rewrite:\n" + answer)
                    .call()
                    .content();
        }
        return answer;
    }

    static boolean isLatinScriptHinglish(String userQuery) {
        return !containsDevanagari(userQuery) && HINGLISH_MARKERS.matcher(userQuery).find();
    }

    static boolean containsDevanagari(String text) {
        return text != null && text.matches("(?s).*[\u0900-\u097F].*");
    }

    static String responseLanguageInstructions(String userQuery) {
        if (isLatinScriptHinglish(userQuery)) {
            return """
                    The user asks in Hinglish using Latin/Roman letters. Answer naturally in
                    conversational Hinglish, also using Latin/Roman letters only. Never use
                    Devanagari, even for Hindi words. For example, write "Policy ke mutabik"
                    and never "नीति के मुताबिक". Match the user's Hinglish style.
                    """;
        }
        if (containsDevanagari(userQuery)) {
            return "The user asks in Hindi. Answer in natural Hindi using Devanagari script.";
        }
        return "The user asks in English. Answer in clear, natural English.";
    }

    private List<Document> retrieveDocuments(String userQuery) {
        long retrievalStarted = System.nanoTime();
        List<Document> documents = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(buildRetrievalQuery(userQuery))
                        .topK(MAX_RETRIEVED_CHUNKS)
                        .build()
        );
        List<Document> relevantDocuments = filterRelevantDocuments(documents);
        logger.info("Retrieved {} policy chunks; {} met relevance threshold in {} ms",
                documents.size(), relevantDocuments.size(), elapsedMillis(retrievalStarted));
        return relevantDocuments;
    }

    static String buildRetrievalQuery(String userQuery) {
        String normalizedQuery = userQuery.toLowerCase(Locale.ROOT);
        if (normalizedQuery.contains("short leave")
                || normalizedQuery.matches("(?s).*(\\btime[ -]off\\b|\\bhours?\\b|\\bhrs?\\b|\\bhalf[ -]day\\b).*")) {
            return userQuery
                    + " short leave 2 in a month time off maximum 3 hours beyond 3 hours "
                    + "half day PL beyond 7 hours full day PL pay deduction leave without pay";
        }
        if (normalizedQuery.contains("salary")
                || normalizedQuery.contains("deduct")
                || normalizedQuery.contains("money")
                || normalizedQuery.contains("loss of pay")
                || normalizedQuery.contains("lop")) {
            return userQuery
                    + " paid leave balance leave without pay loss of pay payroll deduction "
                    + "absence without leave approval";
        }
        if (normalizedQuery.contains("leave")
                && (normalizedQuery.contains("paid")
                || normalizedQuery.contains("casual")
                || normalizedQuery.contains("annual")
                || normalizedQuery.contains("total")
                || normalizedQuery.contains("year"))) {
            return userQuery
                    + " Paid Leaves Casual Leave 12 working days per year calendar year January "
                    + "to December leave balance credit by 1st of every month first three months";
        }
        return userQuery + " employee leave policy";
    }

    static List<Document> filterRelevantDocuments(List<Document> documents) {
        return documents.stream()
                .filter(document -> document.getText() != null && !document.getText().isBlank())
                .filter(document -> document.getScore() != null
                        && document.getScore() >= MINIMUM_SIMILARITY_SCORE)
                .toList();
    }

    private String formatContext(List<Document> documents) {
        return documents.stream()
                .map(Document::getText)
                .filter(text -> text != null && !text.isBlank())
                .reduce((first, next) -> first + "\n\n---\n\n" + next)
                .orElse("");
    }

    private String noContextMessage(String userQuery) {
        if (containsDevanagari(userQuery)) {
            return "मुझे इस प्रश्न का उत्तर अपने डेटाबेस में नहीं मिला।";
        }
        return userQuery.matches("(?is).*\\b(kya|kaise|ka|ki|ke|hai|hain|ho|mujhe|mera|meri|mere|chhutti|chutti|batao|btao|kitni|kab|milti|milegi)\\b.*")
                ? "Is query ka answer mere database mein nahi hai."
                : NO_CONTEXT_MESSAGE;
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }
}
