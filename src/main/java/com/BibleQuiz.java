package com;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.io.FileReader;
import java.util.Collections;
import java.util.List;


public class BibleQuiz extends JFrame {
    // Constants
    private static final int TOTAL_QUESTIONS = 15;
    private static final int TIME_PER_QUESTION = 30;
    private static final int MIN_LOADING_TIME = 5000; // 5 seconds minimum loading time
    private static final Color PRIMARY_COLOR = new Color(53, 88, 124);
    private static final Color SECONDARY_COLOR = new Color(240, 240, 240);
    private static final Color CORRECT_COLOR = new Color(46, 139, 87);
    private static final Color INCORRECT_COLOR = new Color(178, 34, 34);
    private static final Color WARNING_COLOR = new Color(220, 20, 60);

    // Application state
    private List<Question> allQuestions;
    private List<Question> quizQuestions;
    private int currentQuestionIndex = 0;
    private int score = 0;
    private Timer questionTimer;
    private Timer feedbackTimer;
    private int timeRemaining;
    private boolean quizActive = false;
    private long loadingStartTime;

    // UI Components
    private JLabel questionLabel, timerLabel, scoreLabel, questionCounter;
    private JButton[] optionButtons = new JButton[4];
    private JPanel mainPanel;
    private CardLayout cardLayout = new CardLayout();
    private JPanel quizPanel, resultPanel, loadingPanel;

    public BibleQuiz() {
        initApplication();
    }

    private void initApplication() {
        configureFrame();
        createLoadingScreen();
        loadingStartTime = System.currentTimeMillis();
        loadQuestionsInBackground();
    }

    private void configureFrame() {
        setTitle("Bible Quiz");
        setSize(900, 700);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(PRIMARY_COLOR);
        setLayout(new BorderLayout());

        mainPanel = new JPanel(cardLayout);
        add(mainPanel, BorderLayout.CENTER);
    }

    private void createLoadingScreen() {
        loadingPanel = new JPanel(new BorderLayout());
        loadingPanel.setBackground(PRIMARY_COLOR);

        JLabel loadingLabel = new JLabel("Loading Bible Questions...", SwingConstants.CENTER);
        loadingLabel.setFont(new Font("SansSerif", Font.BOLD, 32));
        loadingLabel.setForeground(Color.WHITE);

        JProgressBar progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setBorder(BorderFactory.createEmptyBorder(20, 50, 50, 50));

        loadingPanel.add(loadingLabel, BorderLayout.CENTER);
        loadingPanel.add(progressBar, BorderLayout.SOUTH);

        mainPanel.add(loadingPanel, "LOADING");
        cardLayout.show(mainPanel, "LOADING");
    }

    private void loadQuestionsInBackground() {
        new Thread(() -> {
            try {
                // Try to load from current working directory (root)
                File jsonFile = new File("questions.json");
                if (jsonFile.exists()) {
                    try (FileReader reader = new FileReader(jsonFile)) {
                        allQuestions = new Gson().fromJson(reader, new TypeToken<List<Question>>(){}.getType());
                        System.out.println("Loaded " + (allQuestions != null ? allQuestions.size() : 0) +
                                " questions from file: " + jsonFile.getAbsolutePath());
                    }
                } else {
                    // Try to load from classpath as fallback
                    try (java.io.InputStream inputStream = getClass().getClassLoader().getResourceAsStream("questions.json")) {
                        if (inputStream == null) {
                            throw new RuntimeException("questions.json not found in classpath or working directory");
                        }

                        java.io.InputStreamReader reader = new java.io.InputStreamReader(inputStream);
                        allQuestions = new Gson().fromJson(reader, new TypeToken<List<Question>>(){}.getType());
                        System.out.println("Loaded " + (allQuestions != null ? allQuestions.size() : 0) +
                                " questions from classpath resource");
                    }
                }

                // Check if we have enough questions
                if (allQuestions == null || allQuestions.size() < TOTAL_QUESTIONS) {
                    SwingUtilities.invokeLater(() -> showErrorMessage(
                            "Insufficient questions loaded. Minimum " + TOTAL_QUESTIONS + " required, found: " +
                                    (allQuestions == null ? 0 : allQuestions.size())));
                    return;
                }

                // Ensure loading screen shows for at least 5 seconds
                long elapsed = System.currentTimeMillis() - loadingStartTime;
                long remaining = MIN_LOADING_TIME - elapsed;
                if (remaining > 0) {
                    Thread.sleep(remaining);
                }

                SwingUtilities.invokeLater(this::initializeQuizUI);

            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> showErrorMessage("Error loading questions: " + e.getMessage()));
                e.printStackTrace();
            }
        }).start();
    }

    private void showErrorMessage(String message) {
        // Show error dialog with retry option
        Object[] options = {"Retry", "Exit"};
        int choice = JOptionPane.showOptionDialog(this,
                message + "\nPlease ensure questions.json is in the application root directory.",
                "Loading Error",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.ERROR_MESSAGE,
                null,
                options,
                options[0]);

        if (choice == 0) { // Retry
            loadingStartTime = System.currentTimeMillis();
            loadQuestionsInBackground();
        } else { // Exit
            System.exit(1);
        }
    }

    private void initializeQuizUI() {
        createQuizPanel();
        createResultPanel();
        startQuiz();
    }

    private void createQuizPanel() {
        quizPanel = new JPanel(new BorderLayout(20, 20));
        quizPanel.setBackground(SECONDARY_COLOR);
        quizPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Header panel
        JPanel headerPanel = new JPanel(new GridLayout(1, 3, 10, 10));
        headerPanel.setBackground(SECONDARY_COLOR);

        // Question counter
        questionCounter = new JLabel("", SwingConstants.LEFT);
        questionCounter.setFont(new Font("SansSerif", Font.BOLD, 18));

        // Timer
        timerLabel = new JLabel("", SwingConstants.CENTER);
        timerLabel.setFont(new Font("SansSerif", Font.BOLD, 24));
        timerLabel.setForeground(PRIMARY_COLOR);

        // Score
        scoreLabel = new JLabel("Score: 0", SwingConstants.RIGHT);
        scoreLabel.setFont(new Font("SansSerif", Font.BOLD, 18));

        headerPanel.add(questionCounter);
        headerPanel.add(timerLabel);
        headerPanel.add(scoreLabel);

        // Question area
        JPanel questionPanel = new JPanel(new BorderLayout());
        questionPanel.setBackground(Color.WHITE);
        questionPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PRIMARY_COLOR, 2),
                BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        questionLabel = new JLabel("", SwingConstants.CENTER);
        questionLabel.setFont(new Font("Serif", Font.PLAIN, 24));
        questionLabel.setVerticalAlignment(SwingConstants.CENTER);
        questionPanel.add(questionLabel, BorderLayout.CENTER);

        // Options panel
        JPanel optionsPanel = new JPanel(new GridLayout(2, 2, 15, 15));
        optionsPanel.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));
        optionsPanel.setBackground(SECONDARY_COLOR);

        for (int i = 0; i < 4; i++) {
            optionButtons[i] = new JButton();
            optionButtons[i].setFont(new Font("SansSerif", Font.PLAIN, 20));
            optionButtons[i].setBackground(Color.WHITE);
            optionButtons[i].setForeground(Color.BLACK);
            optionButtons[i].setFocusPainted(false);
            optionButtons[i].setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(PRIMARY_COLOR, 1),
                    BorderFactory.createEmptyBorder(10, 10, 10, 10)
            ));
            optionButtons[i].addActionListener(new OptionListener());
            optionsPanel.add(optionButtons[i]);
        }

        // Build layout
        quizPanel.add(headerPanel, BorderLayout.NORTH);
        quizPanel.add(questionPanel, BorderLayout.CENTER);
        quizPanel.add(optionsPanel, BorderLayout.SOUTH);

        mainPanel.add(quizPanel, "QUIZ");
    }

    private void createResultPanel() {
        resultPanel = new JPanel(new BorderLayout(20, 20));
        resultPanel.setBackground(SECONDARY_COLOR);
        resultPanel.setBorder(BorderFactory.createEmptyBorder(50, 50, 50, 50));

        // Result display
        JLabel titleLabel = new JLabel("Quiz Completed", SwingConstants.CENTER);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 36));
        titleLabel.setForeground(PRIMARY_COLOR);

        JLabel resultLabel = new JLabel("", SwingConstants.CENTER);
        resultLabel.setFont(new Font("SansSerif", Font.PLAIN, 28));
        resultLabel.setName("resultLabel");

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 20));
        buttonPanel.setBackground(SECONDARY_COLOR);

        JButton restartButton = createStyledButton("Restart Quiz", PRIMARY_COLOR, Color.WHITE);
        restartButton.addActionListener(e -> restartQuiz());

        JButton exitButton = createStyledButton("Exit", WARNING_COLOR, Color.WHITE);
        exitButton.addActionListener(e -> System.exit(0));

        buttonPanel.add(restartButton);
        buttonPanel.add(exitButton);

        resultPanel.add(titleLabel, BorderLayout.NORTH);
        resultPanel.add(resultLabel, BorderLayout.CENTER);
        resultPanel.add(buttonPanel, BorderLayout.SOUTH);

        mainPanel.add(resultPanel, "RESULT");
    }

    private JButton createStyledButton(String text, Color bgColor, Color fgColor) {
        JButton button = new JButton(text);
        button.setFont(new Font("SansSerif", Font.BOLD, 22));
        button.setBackground(bgColor);
        button.setForeground(fgColor);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(10, 30, 10, 30));
        return button;
    }

    private void startQuiz() {
        // Select random 15 questions
        Collections.shuffle(allQuestions);
        quizQuestions = allQuestions.subList(0, Math.min(TOTAL_QUESTIONS, allQuestions.size()));

        quizActive = true;
        currentQuestionIndex = 0;
        score = 0;

        cardLayout.show(mainPanel, "QUIZ");
        showQuestion();
    }

    private void showQuestion() {
        if (currentQuestionIndex >= quizQuestions.size()) {
            endQuiz();
            return;
        }

        Question q = quizQuestions.get(currentQuestionIndex);

        // Update UI components
        questionCounter.setText("Question " + (currentQuestionIndex + 1) + " of " + quizQuestions.size());
        scoreLabel.setText("Score: " + score);
        questionLabel.setText("<html><div style='text-align:center; padding:10px;'>" +
                q.getQuestion() + "</div></html>");

        // Set option texts
        optionButtons[0].setText("A. " + q.getOptionA());
        optionButtons[1].setText("B. " + q.getOptionB());
        optionButtons[2].setText("C. " + q.getOptionC());
        optionButtons[3].setText("D. " + q.getOptionD());

        // Reset button states
        for (JButton button : optionButtons) {
            button.setEnabled(true);
            button.setBackground(Color.WHITE);
            button.setForeground(Color.BLACK);
        }

        startTimer();
    }

    private void startTimer() {
        timeRemaining = TIME_PER_QUESTION;
        updateTimerDisplay();

        // Stop existing timers if running
        if (questionTimer != null && questionTimer.isRunning()) {
            questionTimer.stop();
        }

        // Create new 30-second timer
        questionTimer = new Timer(1000, e -> {
            timeRemaining--;
            updateTimerDisplay();

            if (timeRemaining <= 0) {
                questionTimer.stop();
                timeExpired();
            }
        });
        questionTimer.start();
    }

    private void updateTimerDisplay() {
        timerLabel.setText(String.format("Time: %02d", timeRemaining));
        timerLabel.setForeground(timeRemaining <= 5 ? WARNING_COLOR : PRIMARY_COLOR);
    }

    private void timeExpired() {
        disableOptions();
        JOptionPane.showMessageDialog(this, "Time's up! Quiz ending.");
        endQuiz();
    }

    private void endQuiz() {
        if (!quizActive) {
            return; // Already ended
        }

        quizActive = false;
        if (questionTimer != null && questionTimer.isRunning()) {
            questionTimer.stop();
        }
        if (feedbackTimer != null && feedbackTimer.isRunning()) {
            feedbackTimer.stop();
        }

        // Calculate results
        int attempted = currentQuestionIndex;
        double percentage = attempted > 0 ? (score * 100.0) / attempted : 0;

        // Find result label by name
        JLabel resultLabel = null;
        for (Component comp : resultPanel.getComponents()) {
            if (comp instanceof JLabel && "resultLabel".equals(comp.getName())) {
                resultLabel = (JLabel) comp;
                break;
            }
        }

        if (resultLabel != null) {
            String resultText = "<html><div style='text-align:center;'>" +
                    "Final Score: <b>" + score + " / " + attempted + "</b><br><br>" +
                    "Accuracy: <b>" + String.format("%.1f", percentage) + "%</b>";

            if (attempted < quizQuestions.size()) {
                resultText += "<br><br><font color='#aa0000'>Quiz ended because time ran out!</font>";
            }

            resultText += "</div></html>";
            resultLabel.setText(resultText);
        }

        // Show results
        cardLayout.show(mainPanel, "RESULT");
    }

    private void restartQuiz() {
        startQuiz();
    }

    private class OptionListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            if (!quizActive) return;

            // Stop the question timer
            questionTimer.stop();
            JButton selectedButton = (JButton) e.getSource();
            disableOptions();

            Question currentQuestion = quizQuestions.get(currentQuestionIndex);
            int selectedIndex = -1;

            // Find which button was selected
            for (int i = 0; i < optionButtons.length; i++) {
                if (optionButtons[i] == selectedButton) {
                    selectedIndex = i;
                    break;
                }
            }

            if (selectedIndex == -1) return;

            // Check answer
            char correctAnswerChar = currentQuestion.getAnswer().charAt(0);
            char userAnswerChar = (char) ('A' + selectedIndex);

            if (userAnswerChar == correctAnswerChar) {
                // Correct answer
                score++;
                selectedButton.setBackground(CORRECT_COLOR);
                selectedButton.setForeground(Color.WHITE);
            } else {
                // Incorrect answer
                blinkRed(selectedButton);
                // Highlight correct answer
                int correctIndex = correctAnswerChar - 'A';
                optionButtons[correctIndex].setBackground(CORRECT_COLOR);
                optionButtons[correctIndex].setForeground(Color.WHITE);
            }

            // Schedule next question after 2 seconds
            feedbackTimer = new Timer(2000, evt -> {
                feedbackTimer.stop();
                currentQuestionIndex++;
                showQuestion();
            });
            feedbackTimer.setRepeats(false);
            feedbackTimer.start();
        }

        private void blinkRed(JButton button) {
            Color originalBg = button.getBackground();
            Color originalFg = button.getForeground();

            Timer blinkTimer = new Timer(200, new ActionListener() {
                int count = 0;

                @Override
                public void actionPerformed(ActionEvent e) {
                    if (count < 6) { // 3 blinks (on-off-on-off-on-off)
                        if (count % 2 == 0) {
                            button.setBackground(INCORRECT_COLOR);
                            button.setForeground(Color.WHITE);
                        } else {
                            button.setBackground(originalBg);
                            button.setForeground(originalFg);
                        }
                        count++;
                    } else {
                        ((Timer) e.getSource()).stop();
                    }
                }
            });
            blinkTimer.start();
        }
    }

    private void disableOptions() {
        for (JButton button : optionButtons) {
            button.setEnabled(false);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            BibleQuiz app = new BibleQuiz();
            app.setVisible(true);
        });
    }
}

class Question {
    private String question;
    private String option_a;
    private String option_b;
    private String option_c;
    private String option_d;
    private String answer;

    // Getters with null checks
    public String getQuestion() { return question != null ? question : ""; }
    public String getOptionA() { return option_a != null ? option_a : ""; }
    public String getOptionB() { return option_b != null ? option_b : ""; }
    public String getOptionC() { return option_c != null ? option_c : ""; }
    public String getOptionD() { return option_d != null ? option_d : ""; }
    public String getAnswer() { return answer != null ? answer : ""; }
}