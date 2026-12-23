package com.example.quanlykiemke;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Xuất CSV (UTF-8 có BOM để Excel đọc đúng tiếng Việt) và chia sẻ. */
public final class CsvUtil {

    private CsvUtil() {
    }

    public static File write(Context context, String fileName,
                             List<String[]> rows) throws Exception {
        File dir = new File(context.getCacheDir(), "exports");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new Exception("Không tạo được thư mục xuất file");
        }
        File file = new File(dir, fileName);

        try (Writer writer = new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            for (String[] row : rows) {
                StringBuilder line = new StringBuilder();
                for (int i = 0; i < row.length; i++) {
                    if (i > 0) line.append(',');
                    line.append(escape(row[i]));
                }
                line.append("\r\n");
                writer.write(line.toString());
            }
        }
        return file;
    }

    public static void share(Context context, File file, String title) {
        Uri uri = FileProvider.getUriForFile(
                context,
                context.getPackageName() + ".fileprovider",
                file
        );

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.putExtra(Intent.EXTRA_SUBJECT, title);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        context.startActivity(Intent.createChooser(intent, title));
    }

    private static String escape(String value) {
        if (value == null) return "";
        boolean needQuote = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        String v = value.replace("\"", "\"\"");
        return needQuote ? "\"" + v + "\"" : v;
    }
}
