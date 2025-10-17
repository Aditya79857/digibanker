package org.example;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;

public class Main extends JFrame {
    private final JTextArea chatArea;
    private final JTextField userInputField;
    private final bankingchatbot chatbot;
    private final frauddetection fraudDetector;

    public Main() {
        String trainingFilePath = "src/main/resources/trainingData.txt";
        String faqFilePath = "src/main/resources/faq.csv";
        String modelPath = "src/main/resources/en-pos-maxtent.bin";

        try {
            chatbot = new bankingchatbot(faqFilePath, trainingFilePath);
            fraudDetector = new frauddetection();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "Error loading chatbot files.",
                    "Initialization Error",
                    JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            throw new RuntimeException(ex);
        }

        chatArea = new JTextArea(20, 50);
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(chatArea);

        userInputField = new JTextField(40);
        JButton sendButton = new JButton("Send");

        JPanel inputPanel = new JPanel(new BorderLayout());
        inputPanel.add(userInputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(scrollPane, BorderLayout.CENTER);
        add(inputPanel, BorderLayout.SOUTH);

        sendButton.addActionListener(this::sendMessage);
        userInputField.addActionListener(this::sendMessage);

        setTitle("DigiBanker: Your Personal Banking Assistant");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(600, 400);
        setLocationRelativeTo(null);
        setVisible(true);

        chatArea.append("DigiBanker:Welcome! How can I assist you today?\n");

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                fraudDetector.showKMeansChart();
                dispose();
            }
        });
    }

    private void sendMessage(ActionEvent e) {
        String userInput = userInputField.getText().trim();
        if (!userInput.isEmpty()) {
            chatArea.append("Customer: " + userInput + "\n");
            userInputField.setText("");
            String response = chatbot.getResponse(userInput);
            chatArea.append("DigiBanker: " + response + "\n");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::new);
    }
}