package io.github.virtuouz.slop.buildlogic

import groovy.transform.CompileStatic
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit
import org.gradle.api.logging.Logger

/**
 * Watches a test server from outside. One that hangs is stopped with its threads written down,
 * so that it fails by name within minutes instead of holding a build machine until that gives up.
 *
 * <p>It hangs if it doesn't end soon after it said it stops, or if its log stays silent for long.
 * The limits are wide: on a busy machine, servers that passed were silent for up to 13 minutes and
 * took up to 7 to stop.
 */
@CompileStatic
class HangWatch implements Runnable {
    /** How the server says that all tests are over. */
    private static final String STOPPING = 'Stopping server'
    private static final long LOOK_EVERY = 1_000
    private static final long FIND_FOR = 120_000

    String task
    /** Whether the task has ended, well or not. The watch ends with it. */
    Closure<Boolean> over
    /** A JVM argument only this server has, in whichever worktree the same build runs. */
    String mark
    File folder
    File log
    File jdk
    File report
    long stopMillis
    long quietMillis
    Logger logger

    private long read
    private Object file
    private String tail = ''

    void start() {
        def thread = new Thread(this, "hang watch of ${task}")
        thread.daemon = true
        thread.start()
    }

    @Override
    void run() {
        try {
            watch()
        } catch (InterruptedException ignored) {
            // The build was stopped.
        } catch (Exception e) {
            logger.warn("${task}: nothing watches for a hang any more: ${e}")
        }
    }

    private void watch() {
        long started = System.currentTimeMillis()
        // An old log of a run that failed says nothing about this one.
        if (log.file) {
            read = log.length()
            file = Files.readAttributes(log.toPath(), BasicFileAttributes).fileKey()
        }
        ProcessHandle server = null
        while (server == null) {
            if (over.call() || System.currentTimeMillis() - started > FIND_FOR) {
                logger.info("${task}: found no test server to watch")
                return
            }
            Thread.sleep(1_000)
            server = find()
        }
        long heard = System.currentTimeMillis()
        long stopping = 0
        while (server.alive && !over.call()) {
            Thread.sleep(LOOK_EVERY)
            long now = System.currentTimeMillis()
            String fresh = null
            try {
                fresh = readOn()
            } catch (IOException ignored) {
                // The log was replaced or is gone this moment. The next look reads it.
            }
            if (fresh != null) {
                heard = now
                if (stopping == 0 && fresh.contains(STOPPING)) {
                    stopping = now
                }
            }
            if (stopping != 0 && now - stopping > stopMillis) {
                end(server, "didn't end within ${stopMillis.intdiv(60_000)} minutes of \"${STOPPING}\"")
                return
            }
            if (now - heard > quietMillis) {
                end(server, "wrote nothing to its log for ${quietMillis.intdiv(60_000)} minutes")
                return
            }
        }
    }

    private ProcessHandle find() {
        Path home = folder.exists() ? folder.toPath().toRealPath() : null
        return ProcessHandle.current().descendants().filter { ProcessHandle process ->
            if (process.info().arguments().map { String[] all -> all.contains(mark) }.orElse(false)) {
                return true
            }
            // Where the arguments can't be read, or went into a file: by the folder it runs in.
            Path cwd = Path.of("/proc/${process.pid()}/cwd")
            try {
                return home != null && Files.isSymbolicLink(cwd) && cwd.toRealPath() == home &&
                        process.info().command().map { String c -> c.contains('java') }.orElse(false)
            } catch (IOException ignored) {
                return false
            }
        }.findFirst().orElse(null)
    }

    /** What the log has gained, or null. Starts again if a new log took its place. */
    private String readOn() {
        if (!log.file) {
            return null
        }
        long length = log.length()
        Object key = Files.readAttributes(log.toPath(), BasicFileAttributes).fileKey()
        if (length < read || key != file) {
            read = 0
            tail = ''
            file = key
        }
        if (length == read) {
            return null
        }
        byte[] bytes = new byte[(int) Math.min(length - read, 1 << 20)]
        new RandomAccessFile(log, 'r').withCloseable { RandomAccessFile file ->
            file.seek(length - bytes.length)
            file.readFully(bytes)
        }
        read = length
        // The words looked for may lie across two readings.
        String text = tail + new String(bytes, StandardCharsets.ISO_8859_1)
        tail = text.substring(Math.max(0, text.length() - STOPPING.length()))
        return text
    }

    private void end(ProcessHandle server, String why) {
        String threads = threads(server)
        report.parentFile.mkdirs()
        report.text = threads
        String message = "The test server of ${task} hung: it ${why}. It was stopped. " +
                "Its threads are above and in ${report}"
        logger.error("\n${threads}\n${message}\n")
        if (System.getenv('GITHUB_ACTIONS') == 'true') {
            println "::error title=Test server hung::${message}"
        }
        server.destroyForcibly()
    }

    private String threads(ProcessHandle server) {
        File jcmd = new File(jdk, 'bin/jcmd' + (System.getProperty('os.name').startsWith('Windows') ? '.exe' : ''))
        if (!jcmd.file) {
            return "No thread dump: ${jcmd} doesn't exist."
        }
        File out = File.createTempFile('threads', '.txt')
        try {
            Process dump = new ProcessBuilder(jcmd.path, server.pid() as String, 'Thread.print')
                    .redirectErrorStream(true)
                    .redirectOutput(out)
                    .start()
            if (!dump.waitFor(60, TimeUnit.SECONDS)) {
                dump.destroyForcibly()
                return "No thread dump: the server didn't answer within a minute.\n${out.text}"
            }
            return out.text
        } catch (IOException e) {
            return "No thread dump: ${e}"
        } finally {
            out.delete()
        }
    }
}
