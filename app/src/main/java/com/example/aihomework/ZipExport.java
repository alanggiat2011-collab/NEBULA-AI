package com.example.aihomework;

import java.io.IOException;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Tách các khối mã trong câu trả lời thành file rồi nén ZIP. */
public final class ZipExport {
    public static Map<String, String> files(String answer) {
        Map<String, String> files = new LinkedHashMap<String, String>();
        StringBuilder body = null;
        String name = null, label = null;
        for (String line : answer.split("\n", -1)) {
            String t = line.trim();
            if (body == null) {
                if (t.startsWith("```")) {
                    body = new StringBuilder();
                    String suggested = label != null ? label : "file_" + (files.size() + 1) + extension(t.substring(3));
                    name = unique(files, suggested == null || suggested.length() == 0 ? "file_" + (files.size() + 1) + ".txt" : suggested);
                    label = null;
                } else if (t.length() > 0) {
                    String plain = t.replace("*", "").replace("`", "").replace("#", "").trim();
                    label = plain.startsWith("FILE:") ? safe(plain.substring(5)) : null;
                }
            } else if (t.equals("```")) {
                files.put(name, body.toString());
                body = null;
            } else {
                body.append(line).append('\n');
            }
        }
        return files;
    }

    private static String safe(String path) {
        StringBuilder out = new StringBuilder();
        for (String part : path.trim().replace('\\', '/').split("/")) {
            if (part.length() == 0 || part.equals(".") || part.equals("..")) continue;
            if (out.length() > 0) out.append('/');
            out.append(part.replace(':', '_'));
        }
        return out.length() == 0 ? null : out.toString();
    }

    private static String unique(Map<String, String> files, String name) {
        String result = name;
        for (int i = 2; files.containsKey(result); i++) result = i + "_" + name;
        return result;
    }

    private static String extension(String language) {
        String l = language.trim().toLowerCase(java.util.Locale.ROOT);
        if (l.equals("python")) return ".py";
        if (l.equals("javascript")) return ".js";
        if (l.equals("c++")) return ".cpp";
        return l.matches("java|html|css|xml|json|c|cpp|php|sql|kt|md") ? "." + l : ".txt";
    }

    public static void write(OutputStream out, String answer) throws IOException {
        Map<String, String> files = files(answer);
        if (files.isEmpty()) files.put("tra_loi.txt", answer);
        ZipOutputStream z = new ZipOutputStream(out);
        try {
            for (Map.Entry<String, String> f : files.entrySet()) {
                z.putNextEntry(new ZipEntry(f.getKey()));
                z.write(f.getValue().getBytes("UTF-8"));
                z.closeEntry();
            }
        } finally {
            z.close();
        }
    }
}
