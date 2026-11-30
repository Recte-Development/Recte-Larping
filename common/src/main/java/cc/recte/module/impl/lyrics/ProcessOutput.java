package cc.recte.module.impl.lyrics;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** What a short-lived helper process such as osascript or playerctl printed. */
final class ProcessOutput {
    final int exitCode;
    final byte[] stdout;
    final byte[] stderr;

    private ProcessOutput(int exitCode, byte[] stdout, byte[] stderr) {
        this.exitCode = exitCode;
        this.stdout = stdout;
        this.stderr = stderr;
    }

    /**
     * Waits for the process, keeping at most {@code limit + 1} bytes of each stream so the caller can tell cut
     * output. Throws when it runs longer than the timeout; the caller destroys the process either way.
     */
    static ProcessOutput collect(Process process, long timeoutMillis, int limit)
            throws IOException, InterruptedException {
        process.getOutputStream().close();
        CompletableFuture<byte[]> stdout =
                CompletableFuture.supplyAsync(() -> readAtMost(process.getInputStream(), limit + 1));
        CompletableFuture<byte[]> stderr =
                CompletableFuture.supplyAsync(() -> readAtMost(process.getErrorStream(), limit + 1));
        if (!process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS)) {
            throw new IOException("The media query took longer than " + timeoutMillis + " ms");
        }
        try {
            return new ProcessOutput(process.exitValue(), stdout.get(1, TimeUnit.SECONDS),
                    stderr.get(1, TimeUnit.SECONDS));
        } catch (ExecutionException | TimeoutException e) {
            throw new IOException("The media query's output could not be read", e);
        }
    }

    private static byte[] readAtMost(InputStream in, int limit) {
        try (InputStream stream = in) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while (bytes.size() < limit
                    && (read = stream.read(buffer, 0, Math.min(buffer.length, limit - bytes.size()))) > 0) {
                bytes.write(buffer, 0, read);
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            // The stream closes under the reader when the process is destroyed; its output is lost either way.
            return new byte[0];
        }
    }
}
