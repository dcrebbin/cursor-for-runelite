package com.example;

import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

import javax.inject.Inject;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

@Slf4j
public class CursorAgentPanel extends PluginPanel
{
    // Track panel instances
    private static final java.util.concurrent.atomic.AtomicInteger panelCounter = new java.util.concurrent.atomic.AtomicInteger(0);
    private final int panelId;
    
    private final CursorAgentClient cursorAgent;
    private final ExampleConfig config;

    private final JTextPane chatArea;
    private JTextField inputField;
    private JButton sendButton;
    private JLabel statusLabel;
    private final StyledDocument chatDocument;

    // Styles for the chat area
    private Style userStyle;
    private Style agentStyle;
    private Style systemStyle;
    
    // Guard against duplicate sends
    private volatile boolean isSending = false;

    private static CursorAgentPanel currentPanel;

    public static CursorAgentPanel getPanel()
    {
        return currentPanel;
    }

    @Inject
    public CursorAgentPanel(CursorAgentClient cursorAgent, ExampleConfig config)
    {
        super(false);
        currentPanel = this;
        this.panelId = panelCounter.incrementAndGet();
        this.cursorAgent = cursorAgent;
        this.config = config;
        
        log.info("Created CursorAgentPanel #{}", panelId);

        setLayout(new BorderLayout());
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setBorder(new EmptyBorder(10, 10, 10, 10));

        // Header panel
        JPanel headerPanel = createHeaderPanel();
        add(headerPanel, BorderLayout.NORTH);

        // Chat area
        chatArea = new JTextPane();
        chatArea.setEditable(false);
        chatArea.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        chatArea.setForeground(Color.WHITE);
        chatArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        chatArea.setBorder(new EmptyBorder(8, 8, 8, 8));

        chatDocument = chatArea.getStyledDocument();
        setupStyles();

        JScrollPane scrollPane = new JScrollPane(chatArea);
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
        scrollPane.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
        scrollPane.setPreferredSize(new Dimension(0, 300));
        add(scrollPane, BorderLayout.CENTER);

        // Input panel
        JPanel inputPanel = createInputPanel();
        add(inputPanel, BorderLayout.SOUTH);

        // Initial status check
        checkAgentStatus();
    }

    private void setupStyles()
    {
        userStyle = chatDocument.addStyle("user", null);
        StyleConstants.setForeground(userStyle, new Color(100, 200, 255));
        StyleConstants.setBold(userStyle, true);

        agentStyle = chatDocument.addStyle("agent", null);
        StyleConstants.setForeground(agentStyle, new Color(144, 238, 144));

        systemStyle = chatDocument.addStyle("system", null);
        StyleConstants.setForeground(systemStyle, new Color(255, 200, 100));
        StyleConstants.setItalic(systemStyle, true);
    }

    private JPanel createHeaderPanel()
    {
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
        headerPanel.setBorder(new EmptyBorder(0, 0, 10, 0));

        JLabel titleLabel = new JLabel("Cursor Agent");
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        headerPanel.add(titleLabel, BorderLayout.WEST);

        statusLabel = new JLabel("Checking...");
        statusLabel.setForeground(Color.YELLOW);
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        headerPanel.add(statusLabel, BorderLayout.EAST);

        return headerPanel;
    }

    private JPanel createInputPanel()
    {
        JPanel inputPanel = new JPanel(new BorderLayout(5, 5));
        inputPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
        inputPanel.setBorder(new EmptyBorder(10, 0, 0, 0));

        inputField = new JTextField();
        inputField.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        inputField.setForeground(Color.WHITE);
        inputField.setCaretColor(Color.WHITE);
        inputField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
            new EmptyBorder(8, 8, 8, 8)
        ));
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 12));

        // Enter key sends the message
        inputField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send");
        inputField.getActionMap().put("send", new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent e)
            {
                sendMessage();
            }
        });

        sendButton = new JButton("Send");
        sendButton.setBackground(new Color(70, 130, 180));
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.setBorder(new EmptyBorder(8, 16, 8, 16));
        sendButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        sendButton.addActionListener(e -> sendMessage());

        JButton clearButton = new JButton("Clear");
        clearButton.setBackground(ColorScheme.MEDIUM_GRAY_COLOR);
        clearButton.setForeground(Color.WHITE);
        clearButton.setFocusPainted(false);
        clearButton.setBorder(new EmptyBorder(8, 12, 8, 12));
        clearButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        clearButton.addActionListener(e -> clearChat());

        JButton testButton = new JButton("Test");
        testButton.setBackground(new Color(100, 100, 50));
        testButton.setForeground(Color.WHITE);
        testButton.setFocusPainted(false);
        testButton.setBorder(new EmptyBorder(8, 12, 8, 12));
        testButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        testButton.addActionListener(e -> test());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        buttonPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
        buttonPanel.add(testButton);
        buttonPanel.add(clearButton);
        buttonPanel.add(sendButton);

        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(buttonPanel, BorderLayout.EAST);

        return inputPanel;
    }

    private void test(){
        System.out.println("System Out: test");
        log.info("!!! [Panel#{}] test() CALLED", panelId);
        appendMessage("System", "Test 1: Running test function.", systemStyle);
    }

    private void checkAgentStatus()
    {
        SwingUtilities.invokeLater(() -> {
            if (cursorAgent != null && cursorAgent.isAvailable())
            {
                statusLabel.setText("● Connected");
                statusLabel.setForeground(new Color(100, 200, 100));
                appendMessage("System", "cursor-agent is ready. Type a message to begin.", systemStyle);
            }
            else
            {
                statusLabel.setText("● Disconnected");
                statusLabel.setForeground(new Color(255, 100, 100));
                appendMessage("System", "cursor-agent not found. Install with:\ncurl https://cursor.com/install -fsS | bash", systemStyle);
            }
        });
    }

    private void sendMessage()
    {
        // Guard against duplicate sends
        if (isSending)
        {
            log.warn("Already sending a message, ignoring duplicate request");
            return;
        }
        
        String message = inputField.getText().trim();
        if (message.isEmpty())
        {
            return;
        }

        // Check if cursorAgent is available
        if (cursorAgent == null)
        {
            log.error("cursorAgent is null!");
            appendMessage("System", "Error: cursor-agent client not initialized", systemStyle);
            return;
        }

        // Set the guard
        isSending = true;
        log.info(">>> [Panel#{}] sendMessage() called with: {}", panelId, message);

        inputField.setText("");
        inputField.setEnabled(false);
        sendButton.setEnabled(false);
        sendButton.setText("...");

        // Display user message
        appendMessage("You", message, userStyle);

        // Send to cursor-agent asynchronously
        try
        {
            log.info(">>> Starting async command...");
            cursorAgent.sendCommandAsync(message)
                .thenAccept(response -> {
                    log.info(">>> Received response (length={})", response != null ? response.length() : "null");
                    SwingUtilities.invokeLater(() -> {
                        if (response != null && !response.isEmpty())
                        {
                            appendMessage("Agent", response, agentStyle);
                        }
                        else
                        {
                            appendMessage("System", "No response received from cursor-agent.", systemStyle);
                        }
                        resetInputState();
                    });
                })
                .exceptionally(e -> {
                    log.error(">>> Exception in async call", e);
                    SwingUtilities.invokeLater(() -> {
                        String errorMsg = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
                        appendMessage("System", "Error: " + errorMsg, systemStyle);
                        resetInputState();
                    });
                    return null;
                });
            log.info(">>> Async command dispatched");
        }
        catch (Exception e)
        {
            log.error(">>> Failed to dispatch async command", e);
            appendMessage("System", "Failed to send command: " + e.getMessage(), systemStyle);
            resetInputState();
        }
    }

    private void resetInputState()
    {
        isSending = false;  // Clear the guard
        inputField.setEnabled(true);
        sendButton.setEnabled(true);
        sendButton.setText("Send");
        inputField.requestFocusInWindow();
    }

    public void appendMessage(String sender, String message, Style style)
    {
        try
        {
            String formattedMessage = String.format("[%s]\n%s\n\n", sender, message);
            chatDocument.insertString(chatDocument.getLength(), formattedMessage, style);

            // Auto-scroll to bottom
            chatArea.setCaretPosition(chatDocument.getLength());
        }
        catch (BadLocationException e)
        {
            log.error("Error appending message to chat", e);
        }
    }

    private void clearChat()
    {
        try
        {
            chatDocument.remove(0, chatDocument.getLength());
            appendMessage("System", "Chat cleared. Ready for new conversation.", systemStyle);
        }
        catch (BadLocationException e)
        {
            log.error("Error clearing chat", e);
        }
    }

    public void refreshStatus()
    {
        checkAgentStatus();
    }

    private void runDiagnostics()
    {
        log.info("!!! [Panel#{}] runDiagnostics() CALLED", panelId);
        appendMessage("System", "Running diagnostics (Panel #" + panelId + ")...", systemStyle);
        
        // Show debug info
        if (cursorAgent != null)
        {
            String debugInfo = cursorAgent.getDebugInfo();
            appendMessage("System", debugInfo, systemStyle);
        }
        
        // First test: run a simple 'ls' command to verify process execution works
        appendMessage("System", "Test 1: Running 'ls' command to verify process execution...", systemStyle);
        
        new Thread(() -> {
            try
            {
                log.info("=== Diagnostic: Testing 'ls' command ===");
                ProcessBuilder pb = new ProcessBuilder("ls", "-la");
                pb.directory(new java.io.File(System.getProperty("user.home")));
                pb.redirectErrorStream(true);
                
                Process process = pb.start();
                log.info("ls process started with PID: {}", process.pid());
                
                StringBuilder output = new StringBuilder();
                try (java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(process.getInputStream())))
                {
                    String line;
                    int lineCount = 0;
                    while ((line = reader.readLine()) != null)
                    {
                        lineCount++;
                        output.append(line).append("\n");
                        log.info("ls output line {}: {}", lineCount, line);
                    }
                    log.info("ls finished reading {} lines", lineCount);
                }
                
                boolean completed = process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
                int exitCode = process.exitValue();
                log.info("ls completed={}, exitCode={}", completed, exitCode);
                
                String result = output.toString().trim();
                SwingUtilities.invokeLater(() -> {
                    appendMessage("System", "ls command SUCCESS! Exit code: " + exitCode + "\nFirst 500 chars:\n" + 
                        (result.length() > 500 ? result.substring(0, 500) + "..." : result), systemStyle);
                    
                    // Now test cursor-agent
                    // testCursorAgent();
                });
            }
            catch (Exception e)
            {
                log.error("ls command FAILED", e);
                SwingUtilities.invokeLater(() -> {
                    appendMessage("System", "ls command FAILED: " + e.getClass().getSimpleName() + ": " + e.getMessage(), systemStyle);
                });
            }
        }).start();
    }
    
    private void testCursorAgent()
    {
        if (cursorAgent == null)
        {
            appendMessage("System", "ERROR: cursorAgent is null!", systemStyle);
            return;
        }
        
        appendMessage("System", "Test 2: Checking cursor-agent authentication...", systemStyle);
        
        new Thread(() -> {
            try
            {
                boolean isAuth = cursorAgent.isAuthenticated();
                SwingUtilities.invokeLater(() -> {
                    if (isAuth)
                    {
                        appendMessage("System", "cursor-agent is authenticated!", systemStyle);
                        appendMessage("System", "Test 3: Sending test prompt 'Hello'...", systemStyle);
                        sendTestPrompt();
                    }
                    else
                    {
                        appendMessage("System", "cursor-agent is NOT authenticated!\nRun in terminal: cursor-agent login", systemStyle);
                    }
                });
            }
            catch (Exception e)
            {
                log.error("Auth check failed", e);
                SwingUtilities.invokeLater(() -> {
                    appendMessage("System", "Auth check FAILED: " + e.getMessage(), systemStyle);
                });
            }
        }).start();
    }
    
    private void sendTestPrompt()
    {
        log.info("!!! [Panel#{}] sendTestPrompt() CALLED", panelId);
        new Thread(() -> {
            try
            {
                appendMessage("System", "Test 4: Sending test prompt 'Hello' to cursor-agent...", systemStyle);

                log.info("[Panel#{}] Running cursor-agent test command...", panelId);
                String response = cursorAgent.sendCommand("Hello", 30);
                appendMessage("System", "Test 5: Response from cursor-agent: " + response, systemStyle);
                SwingUtilities.invokeLater(() -> {
                    appendMessage("System", "cursor-agent test SUCCESS! Response length: " + response.length(), systemStyle);
                    appendMessage("Agent", response, agentStyle);
                });
            }
            catch (Exception e)
            {
                appendMessage("System", "Test 6: Error: " + e.getClass().getSimpleName() + ": " + e.getMessage(), systemStyle);

                log.error("cursor-agent test failed", e);
                SwingUtilities.invokeLater(() -> {
                    appendMessage("System", "cursor-agent test FAILED: " + e.getClass().getSimpleName() + ": " + e.getMessage(), systemStyle);
                });
            }
        }).start();
    }
}

