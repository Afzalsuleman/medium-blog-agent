package dev.afzal.blogagent.claude;

public interface LlmClient {

    /** Sends one prompt and returns the model's final text. {@code web} enables web search and page fetching. */
    String ask(String prompt, boolean web);
}
