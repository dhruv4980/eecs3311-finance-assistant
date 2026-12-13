package com.financeassistant.eval;

import com.financeassistant.agent.AgentAnswer;
import com.financeassistant.config.Config;
import com.financeassistant.controller.AgentController;
import com.financeassistant.db.DatabaseManager;
import com.financeassistant.importer.ImportResult;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent JSON-lines entry point used by KUMA for one evaluation Case. */
public final class EvalMain {
    private static final Gson GSON = new Gson();

    private EvalMain() {
    }

    public static void main(String[] args) {
        if (args.length != 1 || !args[0].equals("--eval-session")) {
            System.err.println("Usage: java -jar finance-assistant.jar --eval-session");
            System.exit(2);
            return;
        }

        try {
            runSession();
        } catch (Exception error) {
            System.err.println("Evaluation failed: " + error.getMessage());
            error.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static void runSession() throws Exception {
        Config config = Config.load();
        if (!config.hasApiKey()) {
            System.err.println("Evaluation needs LLM_API_KEY");
            System.exit(1);
            return;
        }

        Path database = Files.createTempFile("finance-assistant-eval-", ".json");
        database.toFile().deleteOnExit();
        DatabaseManager.open(database);

        AgentController controller = AgentController.fromConfig(config);
        seedData(controller);

        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    System.in, StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                    System.out, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                JsonObject request;
                try {
                    JsonElement parsed = JsonParser.parseString(line);
                    if (!parsed.isJsonObject()) {
                        throw new IllegalArgumentException("Input must be a JSON object");
                    }
                    request = parsed.getAsJsonObject();
                    if (!request.has("id") || !request.has("input") || !request.has("otlp")) {
                        throw new IllegalArgumentException("Input must contain id, input, and otlp");
                    }
                    if (!request.get("input").isJsonPrimitive()
                            || !request.get("input").getAsJsonPrimitive().isString()) {
                        throw new IllegalArgumentException("input must be a string");
                    }
                } catch (RuntimeException parseError) {
                    throw new IllegalArgumentException("Could not parse evaluation input line", parseError);
                }

                String input = request.get("input").getAsString();
                AgentAnswer answer = controller.askQuestion(input);
                for (AgentAnswer.ToolCall call : answer.toolCalls()) {
                    System.err.printf("Tool call: %s args=%s result=%s%n",
                            call.tool(), call.args(), call.resultPreview());
                }
                System.err.println("Answer status: " + answer.status());

                JsonObject response = new JsonObject();
                response.add("id", request.get("id"));
                response.addProperty("output", answer.text());
                response.addProperty("telemetry_export_ok", false);
                out.write(GSON.toJson(response));
                out.newLine();
                out.flush();
            }
        }
    }

    private static void seedData(AgentController controller) throws Exception {
        String configuredDir = System.getenv("EVAL_DATA_DIR");
        File dataDir = new File(configuredDir == null || configuredDir.isBlank()
                ? "sample-data" : configuredDir);
        importStatement(controller, new File(dataDir, "td-chequing-jul-sep-2026.csv"),
                "TD", "Chequing");
        importStatement(controller, new File(dataDir, "cibc-visa-jul-sep-2026.csv"),
                "CIBC", "Visa");
        var scan = controller.detectSubscriptions();
        System.err.printf("Detected %d subscription(s).%n", scan.subscriptions().size());
    }

    private static void importStatement(AgentController controller, File file,
                                       String bank, String account) throws Exception {
        ImportResult preview = controller.previewImport(file, bank, account);
        controller.confirmImport(preview);
    }
}
