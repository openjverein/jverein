package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EncodingErkennungTest
{
  @TempDir
  private Path dir;

  private String erkenne(Charset charset) throws Exception
  {
    Path datei = Files.write(dir.resolve("test.csv"),
        "name;vorname\nMüller;Jörg".getBytes(charset));
    return EncodingErkennung.erkenne(datei.toFile());
  }

  @Test
  void utf8WirdErkannt() throws Exception
  {
    assertEquals("UTF-8", erkenne(StandardCharsets.UTF_8));
  }

  @Test
  void utf8MitBomWirdErkannt() throws Exception
  {
    Path datei = Files.write(dir.resolve("test.csv"),
        "\uFEFFname;vorname\nMüller;Jörg".getBytes(StandardCharsets.UTF_8));
    byte[] inhalt = Files.readAllBytes(datei);
    assertEquals((byte) 0xEF, inhalt[0]);
    assertEquals((byte) 0xBB, inhalt[1]);
    assertEquals((byte) 0xBF, inhalt[2]);
    assertEquals("UTF-8", EncodingErkennung.erkenne(datei.toFile()));
  }

  @Test
  void utf16WirdErkannt() throws Exception
  {
    assertEquals("UTF-16", erkenne(StandardCharsets.UTF_16));
  }

  @Test
  void excelDateiWirdVermutet() throws Exception
  {
    assertEquals("windows-1252", EncodingErkennung.VERMUTET);
    assertEquals(EncodingErkennung.VERMUTET,
        erkenne(Charset.forName("windows-1252")));
  }
}
