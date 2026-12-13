package studybetter.eval;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import studybetter.Config;
import studybetter.agent.RequestRouter;
import studybetter.controller.AgentController;
import studybetter.llm.GeminiClient;
import studybetter.llm.LLMClient;
import studybetter.llm.MockLLMClient;
import studybetter.persistence.DataStore;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** JSON-lines process entry point used by KUMA: one controller and agent per Case. */
public final class EvalMain {
    private EvalMain() {}

    public static void run(String[] args) {
        if (args.length != 1 || !"--eval-session".equals(args[0])) {
            System.err.println("Usage: java -jar Agent.jar --eval-session");
            System.exit(2);
            return;
        }
        Path dataDir = null;
        int exit = 0;
        try {
            dataDir = Files.createTempDirectory("studybetter-eval-");
            DataStore.setDataDirectory(dataDir);
            boolean real = Config.hasApiKey();
            LLMClient llm = real ? new GeminiClient() : new MockLLMClient();
            AgentController controller = new AgentController(llm, real);
            EvalSeed.seed(controller);
            RequestRouter router = new RequestRouter(controller, llm);
            try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
                 PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8)) {
                String line;
                while ((line = in.readLine()) != null) {
                    JsonObject request = JsonParser.parseString(line).getAsJsonObject();
                    String id = request.get("id").getAsString();
                    String input = request.get("input").getAsString();
                    if (!request.has("otlp") || !request.get("otlp").isJsonObject())
                        throw new IllegalArgumentException("Each input must include an otlp object");
                    String answer = router.answer(input);
                    JsonObject response = new JsonObject();
                    response.addProperty("id", id);
                    response.addProperty("output", answer);
                    response.addProperty("telemetry_export_ok", false);
                    out.println(response);
                    if (out.checkError()) throw new IllegalStateException("Response pipe closed");
                }
            }
        } catch (Exception e) {
            System.err.println("Evaluation failed: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            exit = 1;
        } finally {
            if (dataDir != null) deleteTree(dataDir);
        }
        if (exit != 0) System.exit(exit);
    }

    private static void deleteTree(Path root) {
        try (var paths = Files.walk(root)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); }
                catch (Exception e) { System.err.println("Could not remove evaluation data: " + e.getMessage()); }
            });
        } catch (Exception e) {
            System.err.println("Could not clean evaluation data: " + e.getMessage());
        }
    }
}
