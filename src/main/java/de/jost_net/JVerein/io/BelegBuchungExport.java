package de.jost_net.JVerein.io;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.MalformedURLException;
import java.net.URLConnection;
import java.rmi.RemoteException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Image;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.io.RandomAccessSourceFactory;
import com.itextpdf.text.pdf.PdfImportedPage;
import com.itextpdf.text.pdf.RandomAccessFileOrArray;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.PdfWriter;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.SplitbuchungTyp;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Beleg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.BeanUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class BelegBuchungExport implements Exporter
{
  /**
   * Höhe die der Beleg mindestens haben muss, wenn kleiner wird er auf eine
   * neue Seite gedruckt.
   */
  private static final float MIN_HEIGHT = 150;

  private final List<PdfReader> pdfReaders = new ArrayList<>();

  private BigDecimal summeBetrag;

  @Override
  public String getName()
  {
    return "PDF Belege mit Buchungsdaten";
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType)
  {
    if (!Buchung.class.isAssignableFrom(objectType))
    {
      return null;
    }

    IOFormat f = new IOFormat()
    {
      @Override
      public String getName()
      {
        return BelegBuchungExport.this.getName();
      }

      @Override
      public String[] getFileExtensions()
      {
        return new String[] { "*.pdf" };
      }
    };

    return new IOFormat[] { f };
  }

  @Override
  public void doExport(Object[] objects, Map<Filter, String> filterMap,
      File file, ExportLayoutParam params, ProgressMonitor monitor)
      throws ApplicationException, DocumentException, IOException
  {
    pdfReaders.clear();

    if (file.isDirectory())
    {
      throw new ApplicationException("Datei ist ein Verzeichnis");
    }

    if (objects == null || objects.length == 0)
    {
      throw new ApplicationException("Keine Buchungen vorhanden.");
    }

    Map<Beleg, List<Buchung>> belegMap = new LinkedHashMap<>();
    List<Buchung> buchungOhneBeleg = new ArrayList<>();

    for (Object o : objects)
    {
      if (o instanceof Buchung buchung)
      {
        DBIterator<Beleg> it = buchung.getBelegList();
        // Haupt- und Gegenbuchungen werden nicht ausgegeen
        if (!it.hasNext() && (buchung.getSplitTyp() == null
            || buchung.getSplitTyp() == SplitbuchungTyp.SPLIT))
        {
          buchungOhneBeleg.add(buchung);
        }
        while (it.hasNext())
        {
          Beleg beleg = findBeleg(belegMap, it.next());
          belegMap.computeIfAbsent(beleg, k -> new ArrayList<>()).add(buchung);
        }
      }
    }

    if (belegMap.isEmpty())
    {
      throw new ApplicationException(
          "Keine Belege zu den Buchungen vorhanden.");
    }

    try (Reporter reporter = new Reporter(new FileOutputStream(file), params))
    {
      int i = 0;
      for (Entry<Beleg, List<Buchung>> entry : belegMap.entrySet())
      {
        Beleg beleg = entry.getKey();

        if (i > 0)
        {
          reporter.newPage();
        }
        addBuchung(reporter, params, beleg, entry.getValue());

        addBeleg(reporter, params, beleg);

        monitor.setPercentComplete(++i * 100 / belegMap.size());
      }
      if (!buchungOhneBeleg.isEmpty())
      {
        reporter.newPage();
        addBuchung(reporter, params, null, buchungOhneBeleg);
      }
    }
    finally
    {
      for (PdfReader reader : pdfReaders)
      {
        reader.close();
      }
      pdfReaders.clear();
    }
  }

  /**
   * Schreibt die Buchungsdaten in das PDF
   * 
   * @param reporter
   * @param params
   * @param beleg
   * @param buchungen
   * @throws DocumentException
   * @throws RemoteException
   */
  private void addBuchung(Reporter reporter, ExportLayoutParam params,
      Beleg beleg, List<Buchung> buchungen)
      throws DocumentException, RemoteException
  {
    addBelegKopf(reporter, params, beleg, 0, 0);

    boolean steuerInBuchung = (Boolean) Einstellungen
        .getEinstellung(Property.STEUERINBUCHUNG);
    boolean klasseInBuchung = (Boolean) Einstellungen
        .getEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG);

    reporter.addHeaderColumn("Datum", Element.ALIGN_LEFT, 15,
        params.getColorHeader(), params.getFontHeader());
    reporter.addHeaderColumn("Text", Element.ALIGN_LEFT, 30,
        params.getColorHeader(), params.getFontHeader());
    reporter.addHeaderColumn("Name", Element.ALIGN_LEFT, 25,
        params.getColorHeader(), params.getFontHeader());
    reporter.addHeaderColumn("Betrag", Element.ALIGN_LEFT, 15,
        params.getColorHeader(), params.getFontHeader());
    if (steuerInBuchung)
    {
      reporter.addHeaderColumn("Steuer", Element.ALIGN_LEFT, 12,
          params.getColorHeader(), params.getFontHeader());
    }
    reporter.addHeaderColumn("Konto", Element.ALIGN_LEFT, 15,
        params.getColorHeader(), params.getFontHeader());
    reporter.addHeaderColumn("Buchungsart", Element.ALIGN_LEFT, 15,
        params.getColorHeader(), params.getFontHeader());
    if (klasseInBuchung)
    {
      reporter.addHeaderColumn("Buchungsklasse", Element.ALIGN_LEFT, 15,
          params.getColorHeader(), params.getFontHeader());
    }
    reporter.createHeader(100f, Element.ALIGN_LEFT);

    summeBetrag = BigDecimal.ZERO;

    for (Buchung buchung : buchungen)
    {
      BigDecimal betrag = buchung.getBetrag() != null ? buchung.getBetrag()
          : BigDecimal.ZERO;

      summeBetrag = summeBetrag.add(betrag);

      reporter.addColumn(buchung.getDatum(), Element.ALIGN_LEFT,
          params.getFontNormal());

      reporter.addColumn(buchung.getZweck(), Element.ALIGN_LEFT,
          params.getFontNormal());

      reporter.addColumn(buchung.getName(), Element.ALIGN_LEFT,
          params.getFontNormal());

      reporter.addColumn(betrag, null, params.getFontNormal(), false);

      if (steuerInBuchung)
      {
        String steuer = "";
        if (buchung.getSteuer() != null)
        {
          steuer = buchung.getSteuer().getName();
        }

        reporter.addColumn(steuer, Element.ALIGN_RIGHT, params.getFontNormal());
      }

      reporter.addColumn(buchung.getKonto().getNummer(), Element.ALIGN_LEFT,
          params.getFontNormal());

      reporter.addColumn(
          buchung.getBuchungsart() == null ? ""
              : buchung.getBuchungsart().getBezeichnung(),
          Element.ALIGN_LEFT, params.getFontNormal());

      if (klasseInBuchung)
      {
        reporter.addColumn(
            buchung.getBuchungsklasse() == null ? ""
                : buchung.getBuchungsklasse().getBezeichnung(),
            Element.ALIGN_LEFT, params.getFontNormal());
      }
    }

    // Summenzeile
    reporter.addColumn("Summen", Element.ALIGN_RIGHT, params.getColorTable(),
        true, params.getFontFett(), 3);

    reporter.addColumn(summeBetrag, params.getColorTable(),
        params.getFontFett(), false);

    int trailingColumns = 2 + (steuerInBuchung ? 1 : 0)
        + (klasseInBuchung ? 1 : 0);
    reporter.addColumn("", Element.ALIGN_RIGHT, params.getColorTable(), true,
        params.getFontFett(), trailingColumns);

    reporter.closeTable();
  }

  /**
   * Druckt den Beleg in das PDF unter die Buchungsdaten, wenn nicht genug Platz
   * vorhanden ist, wird er auf eine neue Seite geschrieben.
   * 
   * @param reporter
   * @param params
   * @param beleg
   * @throws IOException
   * @throws DocumentException
   */
  private void addBeleg(Reporter reporter, ExportLayoutParam params,
      Beleg beleg) throws IOException, DocumentException
  {
    try
    {
      File file = beleg.getFile();
      PdfWriter writer = reporter.getWriter();
      Document doc = reporter.getDocument();

      if (writer.getVerticalPosition(true) - params.getUnten() < MIN_HEIGHT)
      {
        reporter.newPage();
        addBelegKopf(reporter, params, beleg, 0, 0);
      }

      String mimeType = getMimeType(file);

      if ("application/pdf".equals(mimeType))
      {
        addPdfBeleg(reporter, params, beleg, file);
      }
      else if ("image/jpeg".equals(mimeType) || "image/png".equals(mimeType))
      {
        addBildBeleg(doc, writer, params, beleg, file);
      }
      else if ("text/plain".equals(mimeType))
      {
        addTextBeleg(doc, beleg, file, params.getFontNormal());
      }
      else
      {
        addFehlertext(reporter, params, "Nicht unterstütztes Belegformat: "
            + mimeType + "\n Datei: " + file.getName());
      }
    }
    catch (ApplicationException e)
    {
      addFehlertext(reporter, params, e.getMessage());
    }
  }

  private String getMimeType(File file) throws IOException
  {
    byte[] header;
    try (InputStream input = new BufferedInputStream(
        Files.newInputStream(file.toPath())))
    {
      input.mark(1024);
      header = input.readNBytes(1024);
      if (new String(header, StandardCharsets.ISO_8859_1).contains("%PDF-"))
      {
        return "application/pdf";
      }

      input.reset();
      String mimeType = URLConnection.guessContentTypeFromStream(input);
      if (mimeType != null)
      {
        return mimeType;
      }
    }

    return Files.probeContentType(file.toPath());
  }

  private void addFehlertext(Reporter reporter, ExportLayoutParam params,
      String text) throws DocumentException
  {
    Font font = new Font(params.getFontNormal());
    font.setSize(20);

    Paragraph paragraph = new Paragraph(text, font);
    paragraph.setAlignment(Element.ALIGN_CENTER);
    paragraph.setSpacingBefore(20);
    reporter.add(paragraph);
  }

  private void addPdfBeleg(Reporter reporter, ExportLayoutParam params,
      Beleg beleg, File file) throws IOException, DocumentException
  {
    // Vermeidet Memory-Mapped-Dateien, die Windows auch nach dem Schließen
    // noch sperren können.
    RandomAccessFileOrArray source = new RandomAccessFileOrArray(
        new RandomAccessSourceFactory().setUsePlainRandomAccess(true)
            .createBestSource(file.getAbsolutePath()));
    PdfReader reader = new PdfReader(source, null);
    // Reader muss bis zum Schließen des Dokuments geöffnet bleiben.
    pdfReaders.add(reader);
    PdfWriter writer = reporter.getWriter();
    Document doc = reporter.getDocument();

    for (int p = 1; p <= reader.getNumberOfPages(); p++)
    {
      if (p > 1)
      {
        reporter.newPage();
        addBelegKopf(reporter, params, beleg, p, reader.getNumberOfPages());
      }

      float availableHeight = writer.getVerticalPosition(true)
          - params.getUnten();
      float availableWidth = doc.getPageSize().getWidth() - params.getLinks()
          - params.getRechts();

      PdfImportedPage page = writer.getImportedPage(reader, p);
      float scale = Math.min(availableWidth / page.getWidth(),
          availableHeight / page.getHeight());

      float x = (availableWidth - page.getWidth() * scale) / 2
          + params.getLinks();
      float y = (availableHeight - page.getHeight() * scale) / 2
          + params.getUnten();

      writer.getDirectContent().addTemplate(page, scale, 0, 0, scale, x, y);
    }
  }

  private void addBildBeleg(Document doc, PdfWriter writer,
      ExportLayoutParam params, Beleg beleg, File file)
      throws MalformedURLException, IOException, DocumentException
  {
    Image image = Image.getInstance(file.getAbsolutePath());

    float availableHeight = writer.getVerticalPosition(true)
        - params.getUnten();
    float availableWidth = doc.getPageSize().getWidth() - params.getLinks()
        - params.getRechts();
    image.scaleToFit(availableWidth, availableHeight);

    float x = (availableWidth - image.getScaledWidth()) / 2 + params.getLinks();
    float y = (availableHeight - image.getScaledHeight()) / 2
        + params.getUnten();

    image.setAbsolutePosition(x, y);

    writer.getDirectContent().addImage(image);
  }

  private void addTextBeleg(Document doc, Beleg beleg, File file, Font font)
      throws IOException, DocumentException
  {
    byte[] bytes = Files.readAllBytes(file.toPath());
    String text = new String(bytes, StandardCharsets.UTF_8);
    if (text.indexOf('\uFFFD') >= 0)
    {
      text = new String(bytes, Charset.forName("windows-1252"));
    }

    // UTF-8-BOM entfernen
    if (!text.isEmpty() && text.charAt(0) == '\uFEFF')
    {
      text = text.substring(1);
    }

    Paragraph paragraph = new Paragraph(
        text.replace("\r\n", "\n").replace('\r', '\n'), font);
    paragraph.setLeading(11);
    paragraph.setAlignment(Element.ALIGN_LEFT);
    paragraph.setSpacingBefore(5);
    paragraph.setSpacingAfter(5);
    doc.add(paragraph);
  }

  /**
   * Schribt die Kopfdaten
   * 
   * @param reporter
   * @param params
   * @param beleg
   * @param seite
   * @param seitenGes
   * @throws DocumentException
   * @throws RemoteException
   */
  private void addBelegKopf(Reporter reporter, ExportLayoutParam params,
      Beleg beleg, int seite, int seitenGes)
      throws DocumentException, RemoteException
  {
    String title = (String) Einstellungen.getEinstellung(Property.NAME);
    Paragraph titel = new Paragraph(title, params.getFontHeader());
    titel.setAlignment(Element.ALIGN_CENTER);
    reporter.add(titel);

    reporter.add(new Paragraph());

    StringBuilder sb = new StringBuilder();

    if (beleg != null)
    {
      sb.append("Belegnummer: ");
      sb.append(beleg.getBelegnummer());
      sb.append("     Belegdatum: ");
      sb.append(new JVDateFormatTTMMJJJJ().format(beleg.getDatum()));
    }
    else
    {
      sb.append("Buchungen ohne Beleg");
    }

    if (seitenGes > 0)
    {
      if (summeBetrag != null && summeBetrag.signum() != 0)
      {
        sb.append("    Summe: ");
        sb.append(Einstellungen.BIGDECIMALFORMAT.format(summeBetrag));
      }

      sb.append("   Seite ");
      sb.append(seite);
      sb.append(" von ");
      sb.append(seitenGes);
    }

    Paragraph info = new Paragraph(sb.toString(), params.getFontNormal());
    info.setAlignment(Element.ALIGN_CENTER);
    info.setSpacingAfter(10);

    reporter.add(info);
  }

  private Beleg findBeleg(Map<Beleg, ?> map, Beleg beleg) throws RemoteException
  {
    for (Beleg b : map.keySet())
    {
      if (BeanUtil.equals(b, beleg))
        return b;
    }
    return beleg;
  }

  @Override
  public String getDateiname(Map<Filter, String> filterMap, Object[] objects,
      ExportOptionen optionen)
  {
    return VorlageUtil.getName(VorlageTyp.BELEG_BUCHUNGEN_EXPORT_DATEINAME,
        null);
  }

  @Override
  public int getExportDialogOptions()
  {
    return AbstractPartExportDialog.OPTION_NONE;
  }
}
