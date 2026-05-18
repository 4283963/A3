package com.bioinf.compute.service;

import com.bioinf.compute.model.Variant;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.lang.ref.Cleaner;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
public class SmithWatermanAligner implements AutoCloseable {

    private static final Cleaner cleaner = Cleaner.create();
    private final Cleaner.Cleanable cleanable;
    private final NativeResourceCleaner resourceCleaner;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    @Value("${app.native-lib-path:./native}")
    private String nativeLibPath;

    static {
        try {
            String osName = System.getProperty("os.name").toLowerCase();
            String libName = osName.contains("mac") ? "libsmithwaterman.dylib" : "libsmithwaterman.so";
            String libPath = System.getProperty("user.dir") + "/native/" + libName;
            System.load(libPath);
            log.info("Native library loaded successfully from {}", libPath);
        } catch (UnsatisfiedLinkError e) {
            log.warn("Could not load native library: {}", e.getMessage());
            log.info("Will use Java fallback implementation");
        }
    }

    public SmithWatermanAligner() {
        this.resourceCleaner = new NativeResourceCleaner(this);
        this.cleanable = cleaner.register(this, resourceCleaner);
    }

    public native Variant[] processReadsNative(String refSequence, String[] reads);

    public native void releaseNativeMemory();

    public List<Variant> processReads(String refSequence, List<String> reads) {
        if (closed.get()) {
            throw new IllegalStateException("Aligner has been closed");
        }

        try {
            Variant[] result = processReadsNative(refSequence, reads.toArray(new String[0]));
            return List.of(result);
        } catch (UnsatisfiedLinkError e) {
            log.warn("Native method not available, using Java fallback");
            return processReadsJava(refSequence, reads);
        }
    }

    private List<Variant> processReadsJava(String refSequence, List<String> reads) {
        return reads.stream()
                .flatMap(read -> alignAndCallVariants(refSequence, read).stream())
                .toList();
    }

    private List<Variant> alignAndCallVariants(String ref, String query) {
        int m = ref.length();
        int n = query.length();
        int[][] dp = new int[m + 1][n + 1];
        int maxScore = 0;
        int maxI = 0, maxJ = 0;

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                int match = ref.charAt(i - 1) == query.charAt(j - 1) ? 2 : -1;
                dp[i][j] = Math.max(0, Math.max(dp[i - 1][j - 1] + match,
                        Math.max(dp[i - 1][j] - 2, dp[i][j - 1] - 2)));
                if (dp[i][j] > maxScore) {
                    maxScore = dp[i][j];
                    maxI = i;
                    maxJ = j;
                }
            }
        }

        if (maxScore < 20) {
            return List.of();
        }

        StringBuilder alnRef = new StringBuilder();
        StringBuilder alnQuery = new StringBuilder();
        int i = maxI, j = maxJ;
        int startI = i, startJ = j;

        while (i > 0 && j > 0 && dp[i][j] > 0) {
            startI = i;
            startJ = j;
            if (dp[i][j] == dp[i - 1][j - 1] + (ref.charAt(i - 1) == query.charAt(j - 1) ? 2 : -1)) {
                alnRef.insert(0, ref.charAt(i - 1));
                alnQuery.insert(0, query.charAt(j - 1));
                i--;
                j--;
            } else if (dp[i][j] == dp[i - 1][j] - 2) {
                alnRef.insert(0, ref.charAt(i - 1));
                alnQuery.insert(0, '-');
                i--;
            } else {
                alnRef.insert(0, '-');
                alnQuery.insert(0, query.charAt(j - 1));
                j--;
            }
        }

        return extractVariants(alnRef.toString(), alnQuery.toString(), startI - 1);
    }

    private List<Variant> extractVariants(String alnRef, String alnQuery, int startPos) {
        java.util.List<Variant> variants = new java.util.ArrayList<>();
        int refPos = startPos;
        int i = 0;

        while (i < alnRef.length()) {
            if (alnRef.charAt(i) != alnQuery.charAt(i)) {
                if (alnRef.charAt(i) == '-') {
                    StringBuilder ins = new StringBuilder();
                    while (i < alnRef.length() && alnRef.charAt(i) == '-') {
                        ins.append(alnQuery.charAt(i));
                        i++;
                    }
                    variants.add(new Variant(refPos, "", ins.toString(), "INS", 30));
                } else if (alnQuery.charAt(i) == '-') {
                    StringBuilder del = new StringBuilder();
                    int delStart = refPos;
                    while (i < alnRef.length() && alnQuery.charAt(i) == '-') {
                        del.append(alnRef.charAt(i));
                        i++;
                        refPos++;
                    }
                    variants.add(new Variant(delStart, del.toString(), "", "DEL", 30));
                } else {
                    StringBuilder refAllele = new StringBuilder();
                    StringBuilder altAllele = new StringBuilder();
                    int snpStart = refPos;
                    while (i < alnRef.length() && alnRef.charAt(i) != alnQuery.charAt(i) &&
                            alnRef.charAt(i) != '-' && alnQuery.charAt(i) != '-') {
                        refAllele.append(alnRef.charAt(i));
                        altAllele.append(alnQuery.charAt(i));
                        i++;
                        refPos++;
                    }
                    String type = refAllele.length() == 1 && altAllele.length() == 1 ? "SNP" : "MNP";
                    variants.add(new Variant(snpStart, refAllele.toString(), altAllele.toString(), type, 30));
                }
            } else {
                i++;
                refPos++;
            }
        }

        return variants;
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            cleanable.clean();
            log.info("SmithWatermanAligner resources released");
        }
    }

    @PreDestroy
    public void preDestroy() {
        close();
    }

    private static class NativeResourceCleaner implements Runnable {
        private final SmithWatermanAligner aligner;

        NativeResourceCleaner(SmithWatermanAligner aligner) {
            this.aligner = aligner;
        }

        @Override
        public void run() {
            try {
                aligner.releaseNativeMemory();
                log.info("Native memory released via Cleaner");
            } catch (UnsatisfiedLinkError e) {
                log.debug("Native library not loaded, skipping cleanup");
            } catch (Exception e) {
                log.warn("Error during native memory cleanup: {}", e.getMessage());
            }
        }
    }
}
