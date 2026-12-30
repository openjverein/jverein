package de.jost_net.JVerein.util;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Bestimmt das Encoding einer Textdatei aus ihrem Inhalt.
 */
public class EncodingErkennung
{
  /**
   * Wird angenommen, wenn die Datei kein anderes Encoding erkennen lässt.
   * Sicher ist das nicht, denn fast jeder Inhalt ist gültiges windows-1252.
   */
  public static final String VERMUTET = "windows-1252";

  private EncodingErkennung()
  {
  }

  /**
   * Liefert UTF-16, wenn die Datei mit dessen Markierung (BOM) beginnt, UTF-8,
   * wenn der Inhalt gültiges UTF-8 ist (mit oder ohne BOM), sonst windows-1252.
   * So speichert Excel unter Windows CSV-Dateien.
   */
  public static String erkenne(File file) throws IOException
  {
    byte[] inhalt = Files.readAllBytes(file.toPath());
    // "Unicode Text" aus Excel, erkennbar an der Markierung am Anfang
    if (inhalt.length >= 2
        && (inhalt[0] == (byte) 0xFF && inhalt[1] == (byte) 0xFE
            || inhalt[0] == (byte) 0xFE && inhalt[1] == (byte) 0xFF))
    {
      return StandardCharsets.UTF_16.name();
    }
    try
    {
      StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(inhalt));
      return StandardCharsets.UTF_8.name();
    }
    catch (CharacterCodingException e)
    {
      return VERMUTET;
    }
  }
}
