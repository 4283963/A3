package com.bioinf.compute.util;

import lombok.extern.slf4j.Slf4j;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class FastqParser {

    public static List<String> parseReads(String filePath) throws IOException {
        List<String> reads = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            int lineCount = 0;
            StringBuilder sequence = new StringBuilder();
            
            while ((line = reader.readLine()) != null) {
                lineCount++;
                int mod = lineCount % 4;
                
                if (mod == 1) {
                    sequence = new StringBuilder();
                } else if (mod == 2) {
                    reads.add(line.trim().toUpperCase());
                }
            }
        }
        
        log.info("Parsed {} reads from {}", reads.size(), filePath);
        return reads;
    }

    public static List<String> parseFastaReads(String filePath) throws IOException {
        List<String> reads = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            StringBuilder sequence = new StringBuilder();
            
            while ((line = reader.readLine()) != null) {
                if (line.startsWith(">")) {
                    if (sequence.length() > 0) {
                        reads.add(sequence.toString().toUpperCase());
                        sequence = new StringBuilder();
                    }
                } else {
                    sequence.append(line.trim());
                }
            }
            
            if (sequence.length() > 0) {
                reads.add(sequence.toString().toUpperCase());
            }
        }
        
        log.info("Parsed {} sequences from {}", reads.size(), filePath);
        return reads;
    }
}
