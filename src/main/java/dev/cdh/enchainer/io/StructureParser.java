package dev.cdh.enchainer.io;

import dev.cdh.enchainer.model.BracketNotation;
import dev.cdh.enchainer.model.RnaStructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Structure importers used by Enchainer. */
public final class StructureParser {

    public static final List<String> SUPPORTED_EXTENSIONS = List.of(
            "vienna", "dbn", "bpseq", "ct", "stockholm", "sto", "stk", "pdb", "ent", "ench", "fasta", "fa", "fna");

    private static final Pattern BPSEQ = Pattern.compile("^\\s*(\\d+)\\s+([A-Za-z])\\s+(-?\\d+)\\b");
    private static final Pattern CT = Pattern.compile("^\\s*(\\d+)\\s+(\\S)\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)\\s+\\S+");

    private StructureParser() {
    }

    public static boolean isSupportedFile(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        for (String ext : SUPPORTED_EXTENSIONS) {
            if (name.endsWith("." + ext)) return true;
        }
        return false;
    }

    public static List<RnaStructure> parseFile(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        String fileName = file.getFileName().toString();
        String fallback = stripExtension(fileName);
        List<RnaStructure> result = parse(text, fileName, fallback);
        for (RnaStructure s : result) {
            if (s.sourceFormat() == null || s.sourceFormat().isBlank() || "Bracket notation".equals(s.sourceFormat())) {
                s.setSourceFormat(formatFromName(fileName));
            }
            s.setSourcePath(file.toAbsolutePath().toString());
        }
        return result;
    }

    /** Parses text, using the file name for format sniffing. */
    public static List<RnaStructure> parse(String text, String fileName, String fallbackName) {
        String name = fallbackName == null || fallbackName.isBlank() ? stripExtension(fileName) : fallbackName;
        String ext = extension(fileName);
        List<RnaStructure> result;
        switch (ext) {
            case "pdb", "ent" -> result = List.of(PdbParser.parse(text, name));
            case "bpseq" -> result = List.of(parseBpseq(text, name));
            case "ct" -> result = List.of(parseCt(text, name));
            case "stockholm", "sto", "stk" -> result = parseStockholm(text, name);
            case "ench" -> result = List.of(parseScript(text, name));
            case "fasta", "fa", "fna" -> result = parseFasta(text, name);
            case "vienna", "dbn" -> result = parseVienna(text, name);
            default -> result = sniff(text, name);
        }
        if (result == null || result.isEmpty()) throw new IllegalArgumentException("No RNA structures could be read from " + fileName + ".");
        return result;
    }

    private static List<RnaStructure> sniff(String text, String fallbackName) {
        String upper = text.toUpperCase(Locale.ROOT);
        if (upper.contains("STOCKHOLM 1.0")) return parseStockholm(text, fallbackName);
        for (String line : text.split("\\R")) {
            if (line.startsWith("ATOM  ") || line.startsWith("HETATM")) {
                return List.of(PdbParser.parse(text, fallbackName));
            }
        }
        for (String line : text.split("\\R")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            if (BPSEQ.matcher(t).matches()) {
                // CT rows have two more integer columns; BPSEQ stops after three.
                if (!CT.matcher(t).matches()) return List.of(parseBpseq(text, fallbackName));
            }
        }
        for (String line : text.split("\\R")) {
            if (CT.matcher(line.trim()).matches()) return List.of(parseCt(text, fallbackName));
        }
        if (text.contains("enchainer") && (text.contains("structure") || text.contains("bracket"))) {
            return List.of(parseScript(text, fallbackName));
        }
        if (text.lines().anyMatch(l -> l.trim().startsWith(">"))) return parseVienna(text, fallbackName);
        return parseVienna(text, fallbackName);
    }

    // ------------------------------------------------------------------ Vienna / dot-bracket

    public static List<RnaStructure> parseVienna(String text, String fallbackName) {
        List<String> lines = List.of(text.split("\\R", -1));
        List<RnaStructure> result = new ArrayList<>();
        String header = null;
        StringBuilder seq = new StringBuilder();
        StringBuilder bn = new StringBuilder();
        boolean inBracket = false;
        boolean any = false;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith(">")) {
                if (any) {
                    result.add(buildViennaRecord(header, fallbackName, seq, bn, inBracket));
                    seq.setLength(0);
                    bn.setLength(0);
                    inBracket = false;
                    any = false;
                }
                header = line.substring(1).trim();
                continue;
            }
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            any = true;
            if (!inBracket && looksLikeBracketLine(line)) inBracket = true;
            if (inBracket) bn.append(line.replaceAll("\\s+", ""));
            else seq.append(line.replaceAll("\\s+", ""));
        }
        if (any) result.add(buildViennaRecord(header, fallbackName, seq, bn, inBracket));
        if (result.isEmpty()) throw new IllegalArgumentException("No sequence or bracket notation found in Vienna input.");
        return result;
    }

    private static RnaStructure buildViennaRecord(String header, String fallbackName, StringBuilder seq, StringBuilder bn, boolean hadBracket) {
        String sequence = seq.toString();
        String bracket = bn.toString();
        if (hadBracket && bracket.isEmpty()) throw new IllegalArgumentException("A Vienna record contains sequence data but no bracket line.");
        if (sequence.isEmpty() && !bracket.isEmpty()) {
            bracket = BracketNotation.compact(bracket);
            sequence = "N".repeat(bracket.length());
        }
        if (bracket.isEmpty()) bracket = ".".repeat(sequence.replaceAll("\\s+", "").length());
        String name = header == null || header.isBlank() ? fallbackName : header;
        RnaStructure s = RnaStructure.create(name, sequence, bracket);
        s.setSourceFormat("Vienna / dot-bracket");
        return s;
    }

    private static boolean looksLikeBracketLine(String line) {
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '.' || c == '(' || c == ')' || c == '[' || c == ']' || c == '{' || c == '}'
                    || c == '<' || c == '>' || c == '_' || c == '-' || c == ':' || c == ',' || c == '~') {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ BPSEQ

    public static RnaStructure parseBpseq(String text, String fallbackName) {
        TreeMap<Integer, Character> bases = new TreeMap<>();
        TreeMap<Integer, Integer> partnerByNumber = new TreeMap<>();
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            Matcher m = BPSEQ.matcher(line);
            if (!m.find()) continue;
            int index = parseIndex(m.group(1));
            char base = Character.toUpperCase(m.group(2).charAt(0));
            int partner = parseIndex(m.group(3));
            bases.put(index, base);
            partnerByNumber.put(index, partner);
        }
        if (bases.isEmpty()) throw new IllegalArgumentException("No BPSEQ rows found (expected: index base partner).");
        List<Integer> numbers = new ArrayList<>(bases.keySet());
        Map<Integer, Integer> position = new LinkedHashMap<>();
        for (int i = 0; i < numbers.size(); i++) position.put(numbers.get(i), i);
        int n = numbers.size();
        int[] partners = new int[n];
        java.util.Arrays.fill(partners, -1);
        StringBuilder sequence = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            int number = numbers.get(i);
            sequence.append(bases.get(number));
            int p = partnerByNumber.getOrDefault(number, 0);
            if (p > 0 && p != number) {
                Integer pos = position.get(p);
                if (pos == null) throw new IllegalArgumentException("BPSEQ partner " + p + " of residue " + number + " does not exist.");
                partners[i] = pos;
            }
        }
        return RnaStructure.fromPartners(fallbackName, sequence.toString(), partners, "BPSEQ", "");
    }

    // ------------------------------------------------------------------ CT

    public static RnaStructure parseCt(String text, String fallbackName) {
        TreeMap<Integer, Character> bases = new TreeMap<>();
        TreeMap<Integer, Integer> partnerByNumber = new TreeMap<>();
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            Matcher m = CT.matcher(line);
            if (!m.find()) continue;
            int index = parseIndex(m.group(1));
            String baseToken = m.group(2);
            char base = Character.toUpperCase(baseToken.charAt(0));
            if (base < 'A' || base > 'Z') base = 'N';
            int partner = parseIndex(m.group(5));
            bases.put(index, base);
            partnerByNumber.put(index, partner);
        }
        if (bases.isEmpty()) throw new IllegalArgumentException("No CT rows found (expected: index base previous next partner natural).");
        List<Integer> numbers = new ArrayList<>(bases.keySet());
        Map<Integer, Integer> position = new LinkedHashMap<>();
        for (int i = 0; i < numbers.size(); i++) position.put(numbers.get(i), i);
        int n = numbers.size();
        int[] partners = new int[n];
        java.util.Arrays.fill(partners, -1);
        StringBuilder sequence = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            int number = numbers.get(i);
            sequence.append(bases.get(number));
            int p = partnerByNumber.getOrDefault(number, 0);
            if (p > 0 && p != number) {
                Integer pos = position.get(p);
                if (pos == null) throw new IllegalArgumentException("CT partner " + p + " of residue " + number + " does not exist.");
                partners[i] = pos;
            }
        }
        return RnaStructure.fromPartners(fallbackName, sequence.toString(), partners, "CT", "");
    }

    // ------------------------------------------------------------------ Stockholm

    public static List<RnaStructure> parseStockholm(String text, String fallbackName) {
        List<RnaStructure> result = new ArrayList<>();
        StringBuilder block = new StringBuilder();
        for (String line : text.split("\\R", -1)) {
            if (line.trim().equals("//")) {
                if (!block.toString().isBlank()) result.add(parseStockholmBlock(block.toString(), fallbackName + (result.isEmpty() ? "" : " (" + (result.size() + 1) + ")")));
                block.setLength(0);
            } else {
                block.append(line).append('\n');
            }
        }
        if (!block.toString().isBlank()) {
            result.add(parseStockholmBlock(block.toString(), fallbackName + (result.isEmpty() ? "" : " (" + (result.size() + 1) + ")")));
        }
        result.removeIf(java.util.Objects::isNull);
        if (result.isEmpty()) throw new IllegalArgumentException("No Stockholm alignment blocks found.");
        return result;
    }

    private static RnaStructure parseStockholmBlock(String block, String fallbackName) {
        String id = null;
        String description = "";
        StringBuilder ssCons = new StringBuilder();
        StringBuilder rf = new StringBuilder();
        LinkedHashMap<String, StringBuilder> sequences = new LinkedHashMap<>();
        boolean any = false;
        for (String raw : block.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.equalsIgnoreCase("STOCKHOLM 1.0")) continue;
            if (line.startsWith("#=GF")) {
                String[] parts = line.split("\\s+", 3);
                if (parts.length >= 3) {
                    if ("ID".equals(parts[1])) id = parts[2].trim();
                    else if ("DE".equals(parts[1])) description = parts[2].trim();
                }
                continue;
            }
            if (line.startsWith("#=GC")) {
                String[] parts = line.split("\\s+", 3);
                if (parts.length >= 3) {
                    if ("SS_cons".equals(parts[1])) ssCons.append(parts[2].replaceAll("\\s+", ""));
                    else if ("RF".equals(parts[1])) rf.append(parts[2].replaceAll("\\s+", ""));
                }
                continue;
            }
            if (line.startsWith("#")) continue;
            String[] parts = line.split("\\s+", 2);
            if (parts.length < 2) continue;
            String aligned = parts[1].replaceAll("\\s+", "");
            if (aligned.isEmpty()) continue;
            sequences.computeIfAbsent(parts[0], k -> new StringBuilder()).append(aligned);
            any = true;
        }
        if (!any) return null;
        if (ssCons.isEmpty()) throw new IllegalArgumentException("Stockholm alignment has no #=GC SS_cons consensus structure.");
        String seqAligned = !rf.isEmpty() ? rf.toString() : sequences.values().iterator().next().toString();
        String ss = ssCons.toString();
        if (seqAligned.length() != ss.length()) {
            throw new IllegalArgumentException("Stockholm consensus sequence and SS_cons have different alignment lengths ("
                    + seqAligned.length() + " vs " + ss.length() + ").");
        }
        StringBuilder seq = new StringBuilder();
        StringBuilder bracket = new StringBuilder();
        for (int i = 0; i < ss.length(); i++) {
            char base = seqAligned.charAt(i);
            if (base == '.' || base == '-' || base == '~' || base == '_') continue;
            char pair = ss.charAt(i);
            if (pair == '-' || pair == '~') pair = '.';
            seq.append(base);
            bracket.append(pair);
        }
        if (seq.isEmpty()) throw new IllegalArgumentException("Stockholm alignment contains no ungapped consensus residues.");
        RnaStructure s = RnaStructure.create(id == null || id.isBlank() ? fallbackName : id, seq.toString(), bracket.toString());
        s.setDescription(description);
        s.setSourceFormat("Stockholm");
        return s;
    }

    // ------------------------------------------------------------------ FASTA (sequence only)

    public static List<RnaStructure> parseFasta(String text, String fallbackName) {
        List<RnaStructure> result = new ArrayList<>();
        String header = null;
        StringBuilder seq = new StringBuilder();
        boolean any = false;
        for (String raw : text.split("\\R", -1)) {
            String line = raw.trim();
            if (line.startsWith(">")) {
                if (any) result.add(createUnpaired(header, fallbackName, seq, "FASTA"));
                header = line.substring(1).trim();
                seq.setLength(0);
                any = false;
            } else if (!line.isEmpty() && !line.startsWith(";") && !line.startsWith("#")) {
                seq.append(line.replaceAll("\\s+", ""));
                any = true;
            }
        }
        if (any) result.add(createUnpaired(header, fallbackName, seq, "FASTA"));
        if (result.isEmpty()) throw new IllegalArgumentException("No FASTA sequence found.");
        return result;
    }

    private static RnaStructure createUnpaired(String header, String fallbackName, StringBuilder seq, String format) {
        String normalized = BracketNotation.normalizeSequence(seq.toString());
        if (normalized.isEmpty()) throw new IllegalArgumentException("Empty FASTA record.");
        RnaStructure s = RnaStructure.create(header == null || header.isBlank() ? fallbackName : header, normalized, ".".repeat(normalized.length()));
        s.setSourceFormat(format + " (sequence only, no base pairs)");
        return s;
    }

    // ------------------------------------------------------------------ Enchainer script

    public static RnaStructure parseScript(String text, String fallbackName) {
        int structureStart = text.indexOf("structure");
        if (structureStart < 0) throw new IllegalArgumentException("Script has no structure { ... } block.");
        int open = text.indexOf('{', structureStart);
        if (open < 0) throw new IllegalArgumentException("Script has no structure { ... } block.");
        int close = matchingBrace(text, open);
        String body = close > open ? text.substring(open + 1, close) : text.substring(open + 1);
        String seq = stringAssignment(body, "sequence");
        if (seq == null) seq = stringAssignment(body, "seq");
        String bracketValue = stringAssignment(body, "bracket");
        if (bracketValue == null) bracketValue = stringAssignment(body, "value");
        if (bracketValue == null) throw new IllegalArgumentException("Script structure block has no bracket assignment.");
        String name = fallbackName;
        Matcher nm = Pattern.compile("\\bname\\s*=\\s*\"([^\"]+)\"").matcher(text);
        if (nm.find()) name = nm.group(1).trim();
        String bracket = BracketNotation.compact(bracketValue);
        if (seq == null) seq = "N".repeat(bracket.length());
        RnaStructure s = RnaStructure.create(name, seq, bracket);
        s.setSourceFormat("Enchainer script");
        return s;
    }

    private static String stringAssignment(String body, String variable) {
        Matcher m = Pattern.compile("\\b" + Pattern.quote(variable) + "\\s*=\\s*\"([^\"]*)\"").matcher(body);
        if (!m.find()) return null;
        return m.group(1);
    }

    private static int matchingBrace(String text, int open) {
        int depth = 0;
        boolean inString = false;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) inString = !inString;
            if (inString) continue;
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ helpers

    private static int parseIndex(String token) {
        try {
            return Integer.parseInt(token.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid residue index: " + token);
        }
    }

    private static String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot <= 0 ? fileName : fileName.substring(0, dot);
    }

    private static String formatFromName(String fileName) {
        String ext = extension(fileName);
        return switch (ext) {
            case "vienna", "dbn" -> "Vienna / dot-bracket";
            case "bpseq" -> "BPSEQ";
            case "ct" -> "CT";
            case "stockholm", "sto", "stk" -> "Stockholm";
            case "pdb", "ent" -> "PDB";
            case "ench" -> "Enchainer script";
            case "fasta", "fa", "fna" -> "FASTA (sequence only, no base pairs)";
            default -> "Imported file";
        };
    }
}
