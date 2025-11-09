package com.queuectl;

import com.queuectl.commands.*;

import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(
    name = "queuectl",
    version = "1.0.0",
    description = "CLI-based background job queue manager",
    mixinStandardHelpOptions = true,
    subcommands = {
        EnqueueCommand.class,
        ListCommand.class,
        WorkerCommand.class,
        DlqCommand.class,
        ConfigCommand.class,
        StatusCommand.class
    }
)
public class QueueCtl implements Runnable {

    @Override
    public void run() {
        System.out.println("Use 'queuectl --help' to see available commands.");
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new QueueCtl()).execute(args);
        System.exit(exitCode);
    }
}
