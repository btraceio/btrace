/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.btrace.client;

import io.btrace.compiler.oneliner.OnelinerAST.OnelinerNode;
import io.btrace.compiler.oneliner.OnelinerCodeGenerator;
import io.btrace.compiler.oneliner.OnelinerException;
import io.btrace.compiler.oneliner.OnelinerParser;
import io.btrace.compiler.oneliner.OnelinerValidator;
import io.btrace.core.DebugSupport;
import io.btrace.core.JavaVersionCheck;
import io.btrace.core.Messages;
import io.btrace.core.comm.Command;
import io.btrace.core.comm.CommandListener;
import io.btrace.core.comm.ExitCommand;
import io.btrace.core.comm.PrintableCommand;
import io.btrace.core.comm.StatusCommand;
import io.btrace.extension.PermissionPolicy;
import java.io.Console;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sun.misc.Signal;

/**
 * This is the main class for a simple command line BTrace client. It is possible to create a GUI
 * client using the Client class.
 *
 * @author A. Sundararajan
 */
@SuppressWarnings("RedundantThrows")
public final class Main {
  private static final Logger log;

  public static final boolean TRACK_RETRANSFORM;
  public static final int BTRACE_DEFAULT_PORT = 2020;
  public static final String BTRACE_DEFAULT_HOST = "localhost";
  private static final Console con;
  private static final PrintWriter out;
  public static volatile boolean exiting;
  private static boolean DEBUG;
  private static boolean TRUSTED;
  private static boolean DUMP_CLASSES;
  private static String OUTPUT_FILE;
  private static String DUMP_DIR;
  private static boolean ONELINER_MODE;
  private static String ONELINER_SCRIPT;

  static {
    DebugSupport.initLoggers(Boolean.getBoolean("com.sun.btrace.debug"), null);
    // initialize the logger instance
    log = LoggerFactory.getLogger(Main.class);

    if (isDebug()) {
      log.debug("btrace debug mode is set");
    }
    TRACK_RETRANSFORM = Boolean.getBoolean("com.sun.btrace.trackRetransforms");
    if (TRACK_RETRANSFORM) log.debug("trackRetransforms flag is set");
    TRUSTED = Boolean.getBoolean("com.sun.btrace.unsafe");
    TRUSTED |= Boolean.getBoolean("com.sun.btrace.trusted");
    if (TRUSTED) log.debug("btrace trusted mode is set");
    DUMP_CLASSES = Boolean.getBoolean("com.sun.btrace.dumpClasses");
    if (DUMP_CLASSES) log.debug("dumpClasses flag is set");
    DUMP_DIR = System.getProperty("com.sun.btrace.dumpDir", ".");
    if (DUMP_CLASSES) {
      if (log.isDebugEnabled()) log.debug("dumpDir is {}", DUMP_DIR);
    }
    con = suppressConsole(JavaVersionCheck.javaFeatureVersion()) ? null : System.console();
    out = getOutWriter(con);
  }

  /**
   * Whether {@link System#console()} must be bypassed on the given Java feature version.
   *
   * <p>Java 22's console writes standard output to stderr, so the client falls back to {@link
   * System#out} there. The version that matters is the one of the JVM running this client - not
   * {@code JAVA_HOME}, which need not point at it - so this is decided from {@code
   * java.specification.version} rather than by reading a {@code release} file off disk.
   *
   * @param featureVersion a Java feature version, or {@code -1} when it can not be determined
   * @return {@code true} to bypass the console
   */
  static boolean suppressConsole(int featureVersion) {
    return featureVersion == 22;
  }

  @SuppressWarnings("DefaultCharset")
  private static PrintWriter getOutWriter(Console con) {
    return (con != null) ? con.writer() : new PrintWriter(System.out);
  }

  public static void main(String[] args) throws Exception {
    String[] doctorArguments = doctorArguments(args);
    if (doctorArguments != null) {
      int exitCode =
          Doctor.run(
              doctorArguments,
              new PrintWriter(System.out, true),
              new PrintWriter(System.err, true));
      if (exitCode != Doctor.EXIT_READY) {
        System.exit(exitCode);
      }
      return;
    }

    int port = BTRACE_DEFAULT_PORT;
    String host = BTRACE_DEFAULT_HOST;
    String classPath = ".";

    int count = 0;
    boolean hostDefined = false;
    boolean portDefined = false;
    boolean classpathDefined = false;
    String statsdDef = "";
    String compat = null;
    String resumeProbe = null;
    String probeCommand = null;
    String probeCommandArg = null;
    boolean listProbes = false;
    boolean listFailedExtensions = false;
    boolean unattended = false;

    for (int i = 0; i < args.length; i++) {
      String arg = args[i];
      switch (arg) {
        case "-v":
          DEBUG = true;
          DebugSupport.initLoggers(true, log);
          break;
        case "--version":
          System.out.println(Messages.get("btrace.version"));
          return;
        case "-l":
          for (String vm : JpsUtils.listVms()) {
            System.out.println(vm);
          }
          return;
        case "-r":
          if (i < args.length - 1) {
            if (args[i + 1].equalsIgnoreCase("help")) {
              System.out.println(Messages.get("remote.commands.help"));
              return;
            }
          }
          break;
      }
    }

    if (args.length < 2) {
      usage();
    }

    for (; ; ) {
      if (args[count].isEmpty()) {
        // Skip the empty token; must advance count or the loop spins forever.
        count++;
        if (count >= args.length) {
          break;
        }
        continue;
      }
      if (args[count].charAt(0) == '-') {
        if (args.length <= count + 1) {
          usage();
        }
        if (args[count].equals("-p") && !portDefined) {
          try {
            port = Integer.parseInt(args[++count]);
            if (log.isDebugEnabled()) log.debug("accepting port {}", port);
          } catch (NumberFormatException nfe) {
            usage();
          }
          portDefined = true;
        } else if (args[count].equals("-u")) {
          TRUSTED = true;
          log.debug("btrace trusted mode is set");
        } else if (args[count].equals("-o")) {
          OUTPUT_FILE = args[++count];
          if (log.isDebugEnabled()) log.debug("outputFile is {}", OUTPUT_FILE);
        } else if (args[count].equals("-d")) {
          DUMP_CLASSES = true;
          DUMP_DIR = args[++count];
          if (log.isDebugEnabled()) log.debug("dumpDir is {}", DUMP_DIR);
        } else if ((args[count].equals("-cp") || args[count].equals("-classpath"))
            && !classpathDefined) {
          classPath = args[++count];
          if (log.isDebugEnabled()) log.debug("accepting classpath {}", classPath);
          classpathDefined = true;
        } else if (args[count].equals("-statsd")) {
          statsdDef = args[++count];
        } else if (args[count].equals("--compat")) {
          compat = args[++count].toLowerCase(Locale.ROOT);
          if (!PermissionPolicy.COMPAT_BTRACE2.equalsIgnoreCase(compat)) {
            errorExit(
                "Unknown compatibility level '"
                    + compat
                    + "' for --compat; the only known level is "
                    + PermissionPolicy.COMPAT_BTRACE2,
                1);
          }
        } else if (args[count].equals("-v")) {
          // already processed
        } else if (args[count].equals("-host") && !hostDefined) {
          host = args[++count];
          hostDefined = true;
        } else if (args[count].equals("-r")) {
          if (log.isDebugEnabled())
            log.debug("reconnecting to an already active probe {}", resumeProbe);
          resumeProbe = args[++count];
          if (count < args.length - 2 && !args[count + 1].startsWith("-")) {
            probeCommand = args[++count].toLowerCase();
            if (probeCommand.equalsIgnoreCase("event") && count < args.length - 2) {
              probeCommandArg = args[++count];
            }
          }
          if (probeCommand != null && log.isDebugEnabled()) {
            log.debug(
                "executing probe command '{}'{}",
                probeCommand,
                (probeCommandArg != null ? "(" + probeCommandArg + ")" : ""));
          }
        } else if (args[count].equals("-lp")) {
          log.debug("listing active probes");
          listProbes = true;
        } else if (args[count].equals("-le")) {
          log.debug("listing failed extensions");
          listFailedExtensions = true;
        } else if (args[count].equals("-x")) {
          log.debug("submitting probe in unattended mode");
          unattended = true;
        } else if (args[count].equals("-n") || args[count].equals("--oneliner")) {
          ONELINER_MODE = true;
          ONELINER_SCRIPT = args[++count];
          if (log.isDebugEnabled()) log.debug("oneliner: {}", ONELINER_SCRIPT);
        } else {
          usage();
        }
        count++;
        if (count >= args.length) {
          break;
        }
      } else {
        break;
      }
    }

    if (!portDefined) {
      if (log.isDebugEnabled()) log.debug("assuming default port {}", port);
    }

    if (!classpathDefined) {
      if (log.isDebugEnabled()) log.debug("assuming default classpath '{}'", classPath);
    }

    if (args.length < (count + 1)) {
      usage();
    }

    boolean fileMode =
        resumeProbe == null && !listProbes && !listFailedExtensions && !ONELINER_MODE;
    if (fileMode && scriptArgumentMissing(args, count)) {
      errorExit("Missing BTrace script: expected <pid> <btrace source or .class file>", 1);
    }

    String pidArg = args[count];
    Integer pid = null;
    try {
      pid = JpsUtils.findVmByName(pidArg, unattended ? null : terminalChooser());
    } catch (IllegalArgumentException e) {
      errorExit(e.getMessage(), 1);
    }
    if (pid == null) {
      errorExit(
          JpsUtils.isRegexTarget(pidArg)
              ? "Unable to find JVM whose command line matches: " + pidArg
              : "Unable to find JVM with either PID or name: " + pidArg,
          1);
    } else {
      log.info("Attaching BTrace to PID: {}", pid);
    }

    try {
      Client client =
          new Client(
              port,
              OUTPUT_FILE,
              DEBUG,
              TRACK_RETRANSFORM,
              TRUSTED,
              DUMP_CLASSES,
              DUMP_DIR,
              statsdDef);
      client.setCompat(compat);
      if (resumeProbe != null) {
        if (!hostDefined) {
          client.discoverPreparedAgent(pid.toString());
        }
        registerExitHook(client);
        if (con != null) {
          registerSignalHandler(client);
        }
        client.reconnect(
            host,
            resumeProbe,
            createCommandListener(client),
            new String[] {probeCommand, probeCommandArg});
      } else if (listProbes) {
        // Don't register exit hook for list-only operations - they shouldn't remove probes
        client.attach(pid.toString(), null, classPath);
        client.connectAndListProbes(host, createCommandListener(client));
        System.exit(0);
      } else if (listFailedExtensions) {
        // Don't register exit hook for list-only operations - they shouldn't remove probes
        client.attach(pid.toString(), null, classPath);
        client.connectAndListFailedExtensions(host, createCommandListener(client));
        System.exit(0);
      } else {
        String fileName;
        byte[] code;
        String[] btraceArgs;

        if (ONELINER_MODE) {
          // Oneliner mode: parse and generate Java source from oneliner
          try {
            OnelinerNode ast = OnelinerParser.parse(ONELINER_SCRIPT);
            OnelinerValidator.validate(ast, ONELINER_SCRIPT);
            String className = "BTraceOneliner_" + System.currentTimeMillis();
            String javaSource = OnelinerCodeGenerator.generate(ast, className);
            fileName = className + ".java";

            // Extract script args
            btraceArgs = new String[args.length - count - 1];
            if (btraceArgs.length > 0) {
              System.arraycopy(args, count + 1, btraceArgs, 0, btraceArgs.length);
            }

            if (log.isDebugEnabled()) {
              log.debug("Generated BTrace source:\n{}", javaSource);
            }
            if (Boolean.getBoolean("btrace.oneliner.dump")) {
              System.err.println("=== Generated oneliner source (" + fileName + ") ===");
              System.err.println(javaSource);
            }
            code =
                client.compileSource(fileName, javaSource, classPath, new PrintWriter(System.err));
            if (code == null) {
              errorExit("Oneliner compilation failed", 1);
            }
          } catch (OnelinerException e) {
            errorExit(e.getMessage(), 1);
            return;
          }
        } else {
          // File mode: compile from file
          fileName = args[count + 1];
          btraceArgs = new String[args.length - count - 2];
          if (btraceArgs.length > 0) {
            System.arraycopy(args, count + 2, btraceArgs, 0, btraceArgs.length);
          }
          if (!new File(fileName).exists()) {
            errorExit("File not found: " + fileName, 1);
          }
          code = client.compile(fileName, classPath);
          if (code == null) {
            errorExit("BTrace compilation failed", 1);
          }
        }
        if (log.isDebugEnabled()) {
          log.debug("Boot classpath: {}", classPath);
        }
        if (!hostDefined) client.attach(pid.toString(), null, classPath);
        registerExitHook(client);
        if (con != null) {
          registerSignalHandler(client);
        }
        log.debug("submitting the BTrace program");
        CommandListener listener = createCommandListener(client);

        final boolean isUnattended = unattended;
        client.submit(
            host,
            fileName,
            code,
            btraceArgs,
            cmd -> {
              if (isUnattended
                  && cmd.getType() == Command.STATUS
                  && ((StatusCommand) cmd).getFlag() == StatusCommand.STATUS_FLAG
                  && ((StatusCommand) cmd).isSuccess()) {
                // In unattended mode, initiate a graceful disconnect and
                // continue processing so the server can send DISCONNECT
                // with the probe id, which the client prints.
                try {
                  if (log.isDebugEnabled()) {
                    log.debug("initiating unattended disconnect after STATUS OK");
                  }
                  client.disconnect(); // marks disconnected and sends DISCONNECT
                } catch (IOException ioe) {
                  if (log.isDebugEnabled()) {
                    log.debug("error initiating unattended disconnect: {}", ioe.toString());
                  }
                }
                // Continue processing commands so DISCONNECT is handled.
              } else {
                listener.onCommand(cmd);
              }
            });
      }
    } catch (IOException exp) {
      errorExit(exp.getMessage(), 1);
    }
  }

  /**
   * Asks on the terminal which JVM to use when a target matches several; {@code null} without a
   * terminal, so scripted runs fail instead of blocking on input. Uses {@link System#console()}
   * even where {@link #con} is suppressed - routing the prompt to stderr there is harmless.
   */
  private static JpsUtils.VmChooser terminalChooser() {
    Console console = System.console();
    if (console == null) {
      return null;
    }
    return JpsUtils.promptingChooser(prompt -> console.readLine("%s", prompt), console.writer());
  }

  static boolean scriptArgumentMissing(String[] args, int pidIndex) {
    return args.length <= pidIndex + 1;
  }

  static String[] doctorArguments(String[] args) {
    int doctorIndex =
        args.length > 0 && "doctor".equals(args[0])
            ? 0
            : args.length > 1 && "-v".equals(args[0]) && "doctor".equals(args[1]) ? 1 : -1;
    if (doctorIndex < 0) {
      return null;
    }

    String[] doctorArguments = new String[args.length - 1];
    System.arraycopy(args, 0, doctorArguments, 0, doctorIndex);
    System.arraycopy(
        args, doctorIndex + 1, doctorArguments, doctorIndex, args.length - doctorIndex - 1);
    return doctorArguments;
  }

  private static CommandListener createCommandListener(Client client) {
    return cmd -> {
      int type = cmd.getType();
      if (cmd instanceof PrintableCommand) {
        ((PrintableCommand) cmd).print(out);
        out.flush();
      } else if (type == Command.EXIT) {
        exiting = true;
        out.flush();
        ExitCommand ecmd = (ExitCommand) cmd;
        System.exit(ecmd.getExitCode());
      }
      if (type == Command.DISCONNECT) {
        System.exit(0);
      }
    };
  }

  private static void registerExitHook(Client client) {
    log.debug("registering shutdown hook");
    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> {
                  if (!exiting) {
                    try {
                      if (!client.isDisconnected()) {
                        log.debug("sending exit command");
                        client.sendExit(0);
                      } else {
                        // Disconnect already initiated; avoid duplicate sends on shutdown
                        log.debug("client already marked disconnected; skipping shutdown send");
                      }
                    } catch (IOException | IllegalStateException ioexp) {
                      // Streams may already be closed (e.g., unattended mode)
                      if (log.isDebugEnabled()) log.debug(ioexp.toString(), ioexp);
                    }
                  }
                }));
  }

  private static void registerSignalHandler(Client client) {
    log.debug("registering signal handler for SIGINT");
    Signal.handle(
        new Signal("INT"),
        sig -> {
          try {
            con.printf("Please enter your option:\n");
            con.printf(
                "\t1. exit\n"
                    + "\t2. send an event\n"
                    + "\t3. send a named event\n"
                    + "\t4. flush console output\n"
                    + "\t5. list probes\n"
                    + "\t6. detach client\n"
                    + "\t7. list failed extensions\n");
            con.flush();
            String option = con.readLine();
            if (option == null) {
              return;
            }
            option = option.trim();
            switch (option) {
              case "1":
                System.exit(0);
              case "2":
                log.debug("sending event command");
                client.sendEvent();
                break;
              case "3":
                con.printf("Please enter the event name: ");
                String name = con.readLine();
                if (name != null) {
                  log.debug("sending event command");
                  client.sendEvent(name);
                }
                break;
              case "4":
                out.flush();
                break;
              case "5":
                client.listProbes();
                break;
              case "6":
                client.disconnect();
                break;
              case "7":
                client.listFailedExtensions();
                break;
              default:
                con.printf("invalid option!\n");
                break;
            }
          } catch (IOException ioexp) {
            log.debug(ioexp.toString(), ioexp);
          }
        });
  }

  private static void usage() {
    System.err.println(Messages.get("btrace.usage"));
    System.exit(1);
  }

  private static boolean isDebug() {
    return DEBUG;
  }

  private static void errorExit(String msg, int code) {
    exiting = true;
    System.err.println(msg);
    System.exit(code);
  }
}
