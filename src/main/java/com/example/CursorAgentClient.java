package com.example;

import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
public class CursorAgentClient
{
    private static final String CURSOR_AGENT_COMMAND = "agent";
    private static final long DEFAULT_TIMEOUT_SECONDS = 60;
    
    // Track request IDs to debug duplicate calls
    private static final java.util.concurrent.atomic.AtomicInteger requestCounter = new java.util.concurrent.atomic.AtomicInteger(0);
    
    // Instance ID to track if multiple clients exist
    private final int instanceId = System.identityHashCode(this);
    
    public CursorAgentClient()
    {
        log.info("!!! CursorAgentClient CREATED - instanceId={}", instanceId);
    }

    /**
     * Sends a command to cursor-agent and returns the response synchronously.
     * @param prompt The prompt/command to send to cursor-agent
     * @return The response from cursor-agent
     * @throws IOException If an I/O error occurs
     * @throws InterruptedException If the process is interrupted
     */
    public String sendCommand(String prompt) throws IOException, InterruptedException
    {
        return sendCommand(prompt, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * Sends a command to cursor-agent with a custom timeout.
     * @param prompt The prompt/command to send to cursor-agent
     * @param timeoutSeconds Maximum time to wait for response
     * @return The response from cursor-agent
     * @throws IOException If an I/O error occurs
     * @throws InterruptedException If the process is interrupted
     */
    public String sendCommand(String prompt, long timeoutSeconds) throws IOException, InterruptedException
    {
        int requestId = requestCounter.incrementAndGet();
        long startTime = System.currentTimeMillis();

        CursorAgentPanel currentPanel = CursorAgentPanel.getPanel();
        if (currentPanel != null)
        {
            currentPanel.appendMessage("System", "Request #" + requestId + " (instance=" + instanceId + ")", null);
        }

        log.info("╔══════════════════════════════════════════════════════════════╗");
        log.info("║  REQUEST #{} (instance={})                                   ║", requestId, instanceId);
        log.info("╚══════════════════════════════════════════════════════════════╝");
        log.info("[#{}] Prompt: {}", requestId, prompt);
        log.info("[#{}] Timeout: {} seconds", requestId, timeoutSeconds);
        log.info("[#{}] Thread: {}", requestId, Thread.currentThread().getName());
        
        // Build the command: agent --print --force "prompt"
        ProcessBuilder processBuilder = new ProcessBuilder(
            CURSOR_AGENT_COMMAND, "-p", "--force", prompt
        );
        
        // Log the full command being executed
        String fullCommand = String.join(" ", processBuilder.command());
        log.info("Full command: {}", fullCommand);

        if (currentPanel != null)
        {
            currentPanel.appendMessage("System", "Full command: " + fullCommand, null);
        }
        // Set working directory
        processBuilder.directory(new java.io.File(System.getProperty("user.home")));
        log.info("Working directory: {}", processBuilder.directory());
        
        // Merge stdout and stderr
        processBuilder.redirectErrorStream(true);
        
        Process process;
        try
        {
            log.info(">>> Starting process...");
            process = processBuilder.start();
            log.info(">>> Process started - PID: {}", process.pid());
            
            // Close stdin immediately - the prompt is passed as a command-line arg,
            // and many CLI tools wait for EOF on stdin before producing output
            process.getOutputStream().close();
            log.info(">>> Closed stdin to signal no more input");
            
            if (currentPanel != null)
            {
                currentPanel.appendMessage("System", "Process started - PID: " + process.pid(), null);
            }
        }
        catch (IOException e)
        {
            log.error("!!! FAILED to start process: {}", e.getMessage());
            log.error("!!! Is '{}' installed and in PATH?", CURSOR_AGENT_COMMAND);
            if (currentPanel != null)
            {
                currentPanel.appendMessage("System", "Failed to start process: " + e.getMessage(), null);
            }
            throw e;
        }

        StringBuilder output = new StringBuilder();
        int lineCount = 0;
        
        log.info(">>> Reading output stream...");
        if (currentPanel != null)
        {
            currentPanel.appendMessage("System", "Reading output stream...", null);
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream())))
        {
            String line;
            while ((line = reader.readLine()) != null)
            {
                lineCount++;
                output.append(line).append("\n");

                // Defensive: only show non-empty and non-null lines
                String displayLine = (line != null && line.length() > 0)
                        ? (line.length() > 200 ? line.substring(0, 200) + "..." : line)
                        : "";
                log.info("    [{}] {}", lineCount, displayLine);
                if (currentPanel != null && !displayLine.isEmpty())
                {
                    currentPanel.appendMessage("System", "    [" + lineCount + "] " + displayLine, null);
                }
            }
        } catch (IOException ioe) {
            log.error("Error reading process output", ioe);
            if (currentPanel != null) {
                currentPanel.appendMessage("System", "Error reading process output: " + ioe.getMessage(), null);
            }
            throw ioe;
        }
        
        log.info(">>> Finished reading - {} lines total", lineCount);
        if (currentPanel != null)
        {
            currentPanel.appendMessage("System", "Finished reading - " + lineCount + " lines total", null);
        }
        log.info(">>> Waiting for process exit...");
        if (currentPanel != null)
        {
            currentPanel.appendMessage("System", "Waiting for process exit...", null);
        }
        
        boolean completed = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        long elapsedTime = System.currentTimeMillis() - startTime;
        
        if (!completed)
        {
            log.error("!!! TIMEOUT after {} seconds", timeoutSeconds);
            log.error("!!! Partial output ({} lines):", lineCount);
            log.error("{}", output.toString());
            process.destroyForcibly();
            if (currentPanel != null)
            {
                currentPanel.appendMessage("System", "cursor-agent command timed out after " + timeoutSeconds + " seconds", null);
            }
            throw new IOException("cursor-agent command timed out after " + timeoutSeconds + " seconds");
        }

        int exitCode = process.exitValue();
        
        log.info("╔══════════════════════════════════════════════════════════════╗");
        log.info("║              CURSOR-AGENT RESPONSE                           ║");
        log.info("╚══════════════════════════════════════════════════════════════╝");
        log.info("Exit code: {}", exitCode);
        log.info("Execution time: {} ms", elapsedTime);
        log.info("Total lines: {}", lineCount);
        log.info("Output length: {} chars", output.length());
        
        if (currentPanel != null)
        {
            currentPanel.appendMessage("System", "Exit code: " + exitCode, null);
            currentPanel.appendMessage("System", "Execution time: " + elapsedTime + " ms", null);
            currentPanel.appendMessage("System", "Total lines: " + lineCount, null);
            currentPanel.appendMessage("System", "Output length: " + output.length() + " chars", null);
        }
        String trimmedOutput = output.toString().trim();
        
        if (exitCode != 0)
        {
            log.warn("!!! Non-zero exit code: {}", exitCode);
            log.warn("Full output:\n{}", trimmedOutput);
        }
        else if (trimmedOutput.isEmpty())
        {
            log.warn("!!! Empty response from cursor-agent");
        }
        else
        {
            log.info("Response preview: {}", 
                trimmedOutput.length() > 300 ? trimmedOutput.substring(0, 300) + "..." : trimmedOutput);
        }
        
        log.info("══════════════════════════════════════════════════════════════════");

        return trimmedOutput;
    }

    /**
     * Sends a command to cursor-agent asynchronously.
     * @param prompt The prompt/command to send to cursor-agent
     * @return A CompletableFuture containing the response
     */
    public CompletableFuture<String> sendCommandAsync(String prompt)
    {
        return sendCommandAsync(prompt, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * Sends a command to cursor-agent asynchronously with custom timeout.
     * @param prompt The prompt/command to send to cursor-agent
     * @param timeoutSeconds Maximum time to wait for response
     * @return A CompletableFuture containing the response
     */
    public CompletableFuture<String> sendCommandAsync(String prompt, long timeoutSeconds)
    {
        return CompletableFuture.supplyAsync(() -> {
            try
            {
                return sendCommand(prompt, timeoutSeconds);
            }
            catch (IOException | InterruptedException e)
            {
                log.error("Error executing cursor-agent command", e);
                throw new RuntimeException("Failed to execute cursor-agent command", e);
            }
        });
    }

    /**
     * Checks if cursor-agent is available on the system.
     * @return true if cursor-agent is available, false otherwise
     */
    public boolean isAvailable()
    {
        log.info("Checking cursor-agent availability...");
        
        try
        {
            ProcessBuilder processBuilder = new ProcessBuilder(CURSOR_AGENT_COMMAND, "--version");
            processBuilder.redirectErrorStream(true);
            
            Process process = processBuilder.start();
            
            // Read version output
            StringBuilder versionOutput = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream())))
            {
                String line;
                while ((line = reader.readLine()) != null)
                {
                    versionOutput.append(line);
                }
            }
            
            boolean completed = process.waitFor(5, TimeUnit.SECONDS);
            
            if (!completed)
            {
                log.warn("cursor-agent availability check timed out after 5 seconds");
                process.destroyForcibly();
                return false;
            }
            
            int exitCode = process.exitValue();
            
            if (exitCode == 0)
            {
                log.info("cursor-agent is available. Version: {}", versionOutput.toString().trim());
                
                // Also check if authenticated
                if (!isAuthenticated())
                {
                    log.warn("cursor-agent is installed but NOT authenticated. Run: cursor-agent login");
                    return false;
                }
                
                return true;
            }
            else
            {
                log.warn("cursor-agent check failed. Exit code: {}", exitCode);
                return false;
            }
        }
        catch (IOException e)
        {
            log.warn("cursor-agent not found in PATH: {}", e.getMessage());
            log.info("To install cursor-agent, run: curl https://cursor.com/install -fsS | bash");
            return false;
        }
        catch (InterruptedException e)
        {
            log.warn("cursor-agent availability check interrupted: {}", e.getMessage());
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * Checks if cursor-agent is authenticated.
     * @return true if authenticated, false otherwise
     */
    public boolean isAuthenticated()
    {
        try
        {
            ProcessBuilder processBuilder = new ProcessBuilder(CURSOR_AGENT_COMMAND, "status");
            processBuilder.redirectErrorStream(true);
            
            Process process = processBuilder.start();
            
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream())))
            {
                String line;
                while ((line = reader.readLine()) != null)
                {
                    output.append(line).append("\n");
                }
            }
            
            boolean completed = process.waitFor(10, TimeUnit.SECONDS);
            
            if (!completed)
            {
                process.destroyForcibly();
                return false;
            }
            
            String statusOutput = output.toString().toLowerCase();
            boolean loggedIn = !statusOutput.contains("not logged in");
            
            if (loggedIn)
            {
                log.info("cursor-agent is authenticated");
            }
            else
            {
                log.warn("cursor-agent is NOT authenticated. Run: cursor-agent login");
            }
            
            return loggedIn;
        }
        catch (IOException | InterruptedException e)
        {
            log.warn("Failed to check cursor-agent authentication: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Returns debug information about the cursor-agent environment.
     * @return A string containing diagnostic information
     */
    public String getDebugInfo()
    {
        StringBuilder info = new StringBuilder();
        info.append("=== cursor-agent Debug Info ===\n");
        info.append("Command: ").append(CURSOR_AGENT_COMMAND).append("\n");
        info.append("Default timeout: ").append(DEFAULT_TIMEOUT_SECONDS).append(" seconds\n");
        info.append("Available: ").append(isAvailable()).append("\n");
        info.append("User home: ").append(System.getProperty("user.home")).append("\n");
        info.append("OS: ").append(System.getProperty("os.name")).append("\n");
        info.append("PATH: ").append(System.getenv("PATH")).append("\n");
        return info.toString();
    }
}