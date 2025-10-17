package org.example;

import weka.clusterers.SimpleKMeans;
import weka.core.*;
import weka.core.converters.ConverterUtils.DataSource;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import org.jfree.chart.*;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.*;

public class frauddetection {
    private Map<String, String[]> transactionMap;
    private Map<String, Integer> userFraudCount;
    private Set<String> blacklistedUsers;
    private Instances transactionsData;
    private SimpleKMeans kMeans;
    private static final long FRAUD_REPORT_WINDOW_HOURS = 48;
    private final String flaggedUsersFile = "src/main/resources/flagged_users.csv";

    public frauddetection() {
        loadTransactionData("src/main/resources/transactions.csv");
        userFraudCount = new HashMap<>();
        blacklistedUsers = new HashSet<>();
        trainKMeansModel();
    }

    private void loadTransactionData(String filePath) {
        transactionMap = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean firstLine = true;
            while ((line = br.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length < 6) continue;
                transactionMap.put(parts[0].trim(), parts);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String userReportsFraud(String transactionId, String userId) {
        if (!transactionMap.containsKey(transactionId)) {
            return "Transaction ID not found.";
        }

        String[] transactionDetails = transactionMap.get(transactionId);

        if (!within48Hours(transactionDetails[3])) {
            return "Reporting window closed! (Only within 48 hours allowed)";
        }

        flagUser(userId);
        return "Transaction " + transactionId + " flagged by user report!";
    }

    private boolean within48Hours(String transactionTime) {
        try {
            if (transactionTime.length() == 16) {
                transactionTime += ":00";
            }
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
            LocalDateTime txnTime = LocalDateTime.parse(transactionTime, formatter);
            LocalDateTime now = LocalDateTime.now();
            Duration duration = Duration.between(txnTime, now);
            return duration.toHours() <= FRAUD_REPORT_WINDOW_HOURS;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private void flagUser(String userId) {
        int count = userFraudCount.getOrDefault(userId, 0) + 1;
        userFraudCount.put(userId, count);
        if (count >= 5) {
            blacklistedUsers.add(userId);
        }
        saveFlaggedUsers();
    }

    private void saveFlaggedUsers() {
        try (PrintWriter writer = new PrintWriter(new FileWriter(flaggedUsersFile))) {
            writer.println("userId,flagCount,blacklisted");
            for (String user : userFraudCount.keySet()) {
                writer.println(user + "," + userFraudCount.get(user) + "," + (blacklistedUsers.contains(user) ? "Yes" : "No"));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private void trainKMeansModel() {
        try {
            ArrayList<Attribute> attributes = new ArrayList<>();
            attributes.add(new Attribute("amount"));
            attributes.add(new Attribute("hour"));

            transactionsData = new Instances("transactions", attributes, 0);

            for (String[] txn : transactionMap.values()) {
                double amount = Double.parseDouble(txn[2]);
                String timestamp = txn[3];
                if (timestamp.length() == 16) {
                    timestamp += ":00";
                }
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
                LocalDateTime txnTime = LocalDateTime.parse(timestamp, formatter);
                double hour = txnTime.getHour();
                Instance instance = new DenseInstance(2);
                instance.setValue(attributes.get(0), amount);
                instance.setValue(attributes.get(1), hour);
                transactionsData.add(instance);
            }

            kMeans = new SimpleKMeans();
            kMeans.setNumClusters(3);
            kMeans.buildClusterer(transactionsData);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void showKMeansChart() {
        try {
            XYSeriesCollection dataset = new XYSeriesCollection();
            XYSeries[] clusters = new XYSeries[kMeans.getNumClusters()];

            for (int i = 0; i < clusters.length; i++) {
                clusters[i] = new XYSeries("Cluster " + i);
            }

            for (int i = 0; i < transactionsData.numInstances(); i++) {
                Instance instance = transactionsData.instance(i);
                int clusterIdx = kMeans.clusterInstance(instance);
                clusters[clusterIdx].add(instance.value(0), instance.value(1));
            }

            for (XYSeries cluster : clusters) {
                dataset.addSeries(cluster);
            }

            JFreeChart chart = ChartFactory.createScatterPlot(
                    "Transaction Clusters (Amount vs Hour)",
                    "Amount (₹)", "Hour of Day",
                    dataset
            );

            ChartPanel panel = new ChartPanel(chart);
            JFrame frame = new JFrame("KMeans Clustering Visualization");
            frame.setContentPane(panel);
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setVisible(true);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
