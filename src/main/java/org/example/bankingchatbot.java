package org.example;

import opennlp.tools.tokenize.SimpleTokenizer;
import opennlp.tools.postag.POSModel;
import opennlp.tools.postag.POSTaggerME;

import java.io.*;
import java.util.*;

public class bankingchatbot {
    private final Map<String, String> faq;
    private final Map<String, List<String>> intentQuestions;
    private final Set<String> commonPOS;
    private final SimpleTokenizer tokenizer;
    private final POSTaggerME posTagger;
    private final frauddetection fraudDetector;

    public bankingchatbot(String faqFile, String trainingFile) throws IOException {
        faq = new HashMap<>();
        intentQuestions = new HashMap<>();
        commonPOS = new HashSet<>(Arrays.asList("IN", "DT", "CC", "TO", "PRP", "PRP$", "UH", ".", ","));
        tokenizer = SimpleTokenizer.INSTANCE;

        try (InputStream modelIn = new FileInputStream("src/main/resources/en-pos-maxtent.bin")) {
            POSModel model = new POSModel(modelIn);
            posTagger = new POSTaggerME(model);
        }

        loadFAQ(faqFile);
        loadTrainingData(trainingFile);

        fraudDetector = new frauddetection();
    }

    private void loadFAQ(String fileName) {
        try (BufferedReader br = new BufferedReader(new FileReader(fileName))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",", 2);
                if (parts.length == 2) {
                    String question = parts[0].trim().toLowerCase();
                    String answer = parts[1].trim();
                    faq.put(question, answer);
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading FAQ file: " + e.getMessage());
        }
    }

    private void loadTrainingData(String fileName) {
        try (BufferedReader br = new BufferedReader(new FileReader(fileName))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(" ", 2);
                if (parts.length == 2) {
                    String intent = parts[0].trim().toLowerCase();
                    String question = parts[1].trim().toLowerCase();
                    intentQuestions.computeIfAbsent(intent, k -> new ArrayList<>()).add(question);
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading training data file: " + e.getMessage());
        }
    }

    public String getResponse(String userInput) {
        userInput = userInput.toLowerCase().trim();

        if (userInput.startsWith("report transaction")) {
            String[] parts = userInput.split(" ");
            if (parts.length >= 3) {
                String transactionId = parts[2];
                return fraudDetector.userReportsFraud(transactionId, "user123");
            } else {
                return "Please specify a valid transaction ID to report.";
            }
        }
        if (faq.containsKey(userInput)) {
            return faq.get(userInput);
        }

        String bestMatch = null;
        int maxKeywordMatches = 0;
        for (String question : faq.keySet()) {
            int matchCount = countKeywordMatches(userInput, question);
            if (matchCount > maxKeywordMatches) {
                maxKeywordMatches = matchCount;
                bestMatch = question;
            }
        }

        if (bestMatch != null && maxKeywordMatches > 0) {
            return faq.get(bestMatch);
        }

        String fuzzyMatch = getClosestMatch(userInput, faq.keySet(), 3);
        if (fuzzyMatch != null) {
            return faq.get(fuzzyMatch);
        }

        String bestIntent = findBestIntent(userInput);
        System.out.println("Best Intent Found: " + bestIntent);

        if (bestIntent != null) {
            for (String question : intentQuestions.get(bestIntent)) {
                if (faq.containsKey(question)) {
                    return faq.get(question);
                }
            }
        }

        return "I'm sorry, I don't understand your question. Can you please rephrase it?";
    }

    private int countKeywordMatches(String userInput, String question) {
        String[] inputTokens = tokenizer.tokenize(userInput);
        String[] questionTokens = tokenizer.tokenize(question);

        String[] posTags = posTagger.tag(inputTokens);

        Set<String> keywords = new HashSet<>();
        for (int i = 0; i < inputTokens.length; i++) {
            if (!commonPOS.contains(posTags[i])) {
                keywords.add(inputTokens[i]);
            }
        }

        int count = 0;
        for (String keyword : keywords) {
            for (String qt : questionTokens) {
                if (qt.contains(keyword)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private String findBestIntent(String userInput) {
        for (Map.Entry<String, List<String>> entry : intentQuestions.entrySet()) {
            for (String question : entry.getValue()) {
                if (countKeywordMatches(userInput, question) > 0) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    private String getClosestMatch(String input, Set<String> candidates, int maxDistance) {
        String closest = null;
        int minDistance = Integer.MAX_VALUE;
        for (String candidate : candidates) {
            int distance = levenshteinDistance(input, candidate);
            if (distance < minDistance && distance <= maxDistance) {
                minDistance = distance;
                closest = candidate;
            }
        }
        return closest;
    }

    private int levenshteinDistance(String s1, String s2) {
        int[][] dp = new int[s1.length() + 1][s2.length() + 1];
        for (int i = 0; i <= s1.length(); i++) dp[i][0] = i;
        for (int j = 0; j <= s2.length(); j++) dp[0][j] = j;

        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1))
                    dp[i][j] = dp[i - 1][j - 1];
                else
                    dp[i][j] = 1 + Math.min(
                            dp[i - 1][j - 1],
                            Math.min(dp[i - 1][j], dp[i][j - 1])
                    );
            }
        }
        return dp[s1.length()][s2.length()];
    }
}