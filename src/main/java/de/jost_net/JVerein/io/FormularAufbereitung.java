/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.io;

import java.awt.Color;
import java.awt.Image;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.mustangproject.BankDetails;
import org.mustangproject.Contact;
import org.mustangproject.DirectDebit;
import org.mustangproject.Invoice;
import org.mustangproject.Item;
import org.mustangproject.Product;
import org.mustangproject.TradeParty;
import org.mustangproject.ZUGFeRD.IZUGFeRDExporter;
import org.mustangproject.ZUGFeRD.TransactionCalculator;
import org.mustangproject.ZUGFeRD.ZUGFeRDExporterFromPDFA;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;
import com.ibm.icu.util.Calendar;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.FontProvider;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.ICC_Profile;
import com.itextpdf.text.pdf.PdfAConformanceException;
import com.itextpdf.text.pdf.PdfAConformanceLevel;
import com.itextpdf.text.pdf.PdfAWriter;
import com.itextpdf.text.pdf.PdfContentByte;
import com.itextpdf.text.pdf.PdfGState;
import com.itextpdf.text.pdf.PdfImportedPage;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.PdfTemplate;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.tool.xml.ElementList;
import com.itextpdf.tool.xml.XMLWorker;
import com.itextpdf.tool.xml.XMLWorkerHelper;
import com.itextpdf.tool.xml.css.CssFile;
import com.itextpdf.tool.xml.css.StyleAttrCSSResolver;
import com.itextpdf.tool.xml.exceptions.RuntimeWorkerException;
import com.itextpdf.tool.xml.html.CssAppliers;
import com.itextpdf.tool.xml.html.CssAppliersImpl;
import com.itextpdf.tool.xml.html.DummyTagProcessor;
import com.itextpdf.tool.xml.html.HTML.Tag;
import com.itextpdf.tool.xml.html.TagProcessorFactory;
import com.itextpdf.tool.xml.html.Tags;
import com.itextpdf.tool.xml.parser.XMLParser;
import com.itextpdf.tool.xml.pipeline.css.CSSResolver;
import com.itextpdf.tool.xml.pipeline.css.CssResolverPipeline;
import com.itextpdf.tool.xml.pipeline.end.ElementHandlerPipeline;
import com.itextpdf.tool.xml.pipeline.html.AbstractImageProvider;
import com.itextpdf.tool.xml.pipeline.html.HtmlPipeline;
import com.itextpdf.tool.xml.pipeline.html.HtmlPipelineContext;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Variable.AllgemeineMap;
import de.jost_net.JVerein.Variable.AllgemeineVar;
import de.jost_net.JVerein.Variable.MitgliedMap;
import de.jost_net.JVerein.Variable.RechnungVar;
import de.jost_net.JVerein.Variable.SpendenbescheinigungMap;
import de.jost_net.JVerein.keys.Fonts;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Formularfeld;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.rmi.Spendenbescheinigung;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.StringTool;
import de.willuhn.datasource.GenericIterator;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.internal.action.Program;
import de.willuhn.jameica.messaging.StatusBarMessage;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class FormularAufbereitung
{
  private Document doc;

  private FileOutputStream fos;

  private PdfWriter writer;

  private File f;

  private boolean encrypt;

  private boolean pdfa;

  // Constanten für QR-Code
  private static final String EPC_STRING = "BCD";

  private static final String EPC_VERSION = "002";

  private static final String EPC_CHARSET_NR = "2"; // 2 = ISO-8859-1, 1 = UTF-8

  private static final String EPC_CHARSET = "ISO-8859-1"; // must match above

  private static final String EPC_ID = "SCT";

  private static final String EPC_EUR = "EUR";

  public FormularAufbereitung(final File f, boolean pdfa, boolean encrypt)
  {
    this.f = f;
    this.pdfa = pdfa;
    this.encrypt = encrypt;
    Fonts.register();
  }

  private void init()
      throws IOException, DocumentException, ApplicationException
  {
    doc = new Document();
    fos = new FileOutputStream(f);

    if (pdfa)
    {
      writer = PdfAWriter.getInstance(doc, fos, PdfAConformanceLevel.PDF_A_3B);

      writer.createXmpMetadata();
      doc.open();
      try
      {
        ICC_Profile icc = ICC_Profile
            .getInstance(Class.forName("org.mustangproject.Invoice")
                .getClassLoader().getResourceAsStream("sRGB.icc"));
        writer.setOutputIntents("Custom", "", "http://www.color.org",
            "sRGB IEC61966-2.1", icc);
      }
      catch (ClassNotFoundException e)
      {
        Logger.error("ICC Profil nicht gefunden", e);
        throw new ApplicationException(
            "Programmfehler: ICC Profil nicht gefunden.");
      }
      writer.setCompressionLevel(9);
    }
    else
    {
      writer = PdfWriter.getInstance(doc, fos);
      if (encrypt)
      {
        writer.setEncryption(null, null,
            PdfWriter.ALLOW_PRINTING | PdfWriter.ALLOW_SCREENREADERS
                | PdfWriter.ALLOW_COPY,
            PdfWriter.ENCRYPTION_AES_256 | PdfWriter.DO_NOT_ENCRYPT_METADATA);
      }
      doc.open();
    }
  }

  public void writeForm(Formular formular, Map<String, Object> map)
      throws IOException, DocumentException, ApplicationException
  {
    writeForm(formular, map, false);
  }

  public void writeForm(Formular formular, Map<String, Object> map, boolean entwurf)
      throws IOException, DocumentException, ApplicationException
  {

    if (doc == null)
    {
      init();
    }
    PdfReader reader = new PdfReader(formular.getInhalt());
    int numOfPages = reader.getNumberOfPages();

    // Get current counter
    Integer zaehler = formular.getZaehler();
    // Get settings and length of counter
    Integer zaehlerLaenge = (Integer) Einstellungen
        .getEinstellung(Property.ZAEHLERLAENGE);

    for (int i = 1; i <= numOfPages; i++)
    {
      doc.setPageSize(reader.getPageSize(i));
      doc.newPage();
      PdfImportedPage page = writer.getImportedPage(reader, i);
      PdfContentByte contentByte = writer.getDirectContent();
      contentByte.addTemplate(page, 0, 0);

      GenericIterator<Formularfeld> it = formular.getFormularfelder(i);

      Boolean increased = false;

      while (it.hasNext())
      {
        Formularfeld f = (Formularfeld) it.next();

        // Increase counter if form field is zaehler or qrcode (counter is
        // needed in QR code, so it needs to be incremented)
        if (!increased && (f.getName().toLowerCase()
            .contains(AllgemeineVar.ZAEHLER.getName().toLowerCase())
            || f.getName().toLowerCase()
                .contains(RechnungVar.QRCODE_SUMME.getName().toLowerCase())))
        {
          zaehler++;
          // Prevent multiple increases by next page
          increased = true;
          // Set new value to field with leading zero to get the defined
          // length
          map.put(AllgemeineVar.ZAEHLER.getName(),
              StringTool.lpad(zaehler.toString(), zaehlerLaenge, "0"));
        }

        goFormularfeld(contentByte, f, map, page);
      }

      if (entwurf)
      {
        addEntwurfHinweis(contentByte);
      }
    }

    // Set counter to form (not yet saved to the DB)
    formular.setZaehler(zaehler);
  }

  private void addEntwurfHinweis(PdfContentByte contentByte)
      throws IOException, DocumentException
  {
    BaseFont font = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
    PdfGState state = new PdfGState();
    state.setFillOpacity(0.35f);

    contentByte.saveState();
    contentByte.setGState(state);
    ColumnText.showTextAligned(contentByte, Element.ALIGN_CENTER,
        new Phrase("ENTWURF", new Font(font, 48, Font.NORMAL, BaseColor.GRAY)),
        contentByte.getPdfDocument().getPageSize().getWidth() / 2,
        contentByte.getPdfDocument().getPageSize().getHeight() / 2, 45);
    contentByte.restoreState();
  }

  private Image getPaymentQRCode(Map<String, Object> fieldsMap)
      throws RemoteException, ApplicationException
  {
    String verwendungszweck = (String) Einstellungen
        .getEinstellung(Property.QRCODETEXTVELOCITY);
    verwendungszweck = VelocityTool.eval(fieldsMap, verwendungszweck);

    String infoToMitglied = (String) Einstellungen
        .getEinstellung(Property.QRCODEINFOM);
    if (null == infoToMitglied)
    {
      infoToMitglied = "";
    }

    StringBuilder sbEpc = new StringBuilder();
    sbEpc.append(EPC_STRING).append("\n");
    sbEpc.append(EPC_VERSION).append("\n");
    sbEpc.append(EPC_CHARSET_NR).append("\n");
    sbEpc.append(EPC_ID).append("\n");
    sbEpc.append((String) Einstellungen.getEinstellung(Property.BIC))
        .append("\n");
    sbEpc.append((String) Einstellungen.getEinstellung(Property.NAME))
        .append("\n");
    sbEpc.append((String) Einstellungen.getEinstellung(Property.IBAN))
        .append("\n");
    sbEpc.append(EPC_EUR);
    // Ersetze das Dezimalkomma durch einen Punkt, um der Spezifikation zu
    // entsprechen

    DecimalFormatSymbols otherSymbols = new DecimalFormatSymbols();
    otherSymbols.setDecimalSeparator('.');
    String betrag = new DecimalFormat("0.00", otherSymbols)
        .format(fieldsMap.get(RechnungVar.QRCODE_SUMME_OFFEN.getName()));
    sbEpc.append(betrag);
    sbEpc.append("\n");
    sbEpc.append("\n"); // currently purpose code not used here
    sbEpc.append("\n"); // Reference not used, unstructured text used instead
    sbEpc.append(
        verwendungszweck.substring(0, Math.min(verwendungszweck.length(), 140)))
        .append("\n"); // trim to 140 chars max.
    sbEpc.append(
        infoToMitglied.substring(0, Math.min(infoToMitglied.length(), 70)));
    // trim to 70 chars max.
    String charset = EPC_CHARSET;
    Map<EncodeHintType, ErrorCorrectionLevel> hintMap = new HashMap<>();
    hintMap.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
    try
    {
      // Der Writer skaliert die Größe nur in ganzahligen Sprüngen. Dazwischen
      // vergrößert sich nur das Padding am Rand.
      // Wir berechnen die Anzahl an Spalten + 4 Padding an jeder Seite, so
      // bekommen wir eine unskalierte Matrix die dann bei der Ausgabe skaliert
      // wird
      String content = new String(sbEpc.toString().getBytes(charset), charset);
      QRCode code = Encoder.encode(content, ErrorCorrectionLevel.M, hintMap);
      int spalten = (1 + code.getVersion().getVersionNumber()) * 4 + 21;
      BitMatrix matrix = new MultiFormatWriter().encode(content,
          BarcodeFormat.QR_CODE, spalten, spalten, hintMap);
      return MatrixToImageWriter.toBufferedImage(matrix);
    }
    catch (UnsupportedEncodingException e1)
    {
      throw new RemoteException("Fehler", e1);
    }
    catch (WriterException e1)
    {
      throw new RemoteException("Fehler", e1);
    }
  }

  /**
   * Schließen des aktuellen Formulars, damit die Datei korrekt gespeichert wird
   * 
   * @throws IOException
   */
  public void closeFormular() throws IOException, PdfAConformanceException
  {
    doc.close();
    writer.close();
    fos.close();
  }

  /**
   * Anzeige des gerade aufbereiteten Formulars.
   * 
   * @throws IOException
   */
  public void showFormular() throws IOException
  {
    GUI.getDisplay().asyncExec(new Runnable()
    {

      @Override
      public void run()
      {
        try
        {
          new Program().handleAction(f);
        }
        catch (ApplicationException ae)
        {
          Application.getMessagingFactory().sendMessage(new StatusBarMessage(
              ae.getLocalizedMessage(), StatusBarMessage.TYPE_ERROR));
        }
      }
    });
  }

  private void goFormularfeld(PdfContentByte contentByte, Formularfeld feld,
      Map<String, Object> map, PdfImportedPage page)
      throws DocumentException, IOException, ApplicationException
  {
    // Fontname aus Key holen, so wird die Fallback Font verwendet, falls die
    // angegebene nicht existiert
    Fonts font = Fonts.getByName(feld.getFont());
    String fontName = font.getName();
    BaseFont baseFont = BaseFont.createFont(font.getResourcePath(),
        BaseFont.IDENTITY_H, true);

    float x = mm2point(feld.getX().floatValue());
    float y = mm2point(feld.getY().floatValue());

    Object val;
    String inhalt = feld.getName();

    boolean isHtml = inhalt.matches("(?si).*</(p|span|div|h[1-6]|b|i|u|s|table|"
        + "ol|ul|strong|small|a|em|font|sub|sup|pre|code|blockquote)>.*");

    // (Alte) Felder mit nur einer Variable direkt aus der Map holen
    if (inhalt.matches("^\\$?[a-zA-Z0-9_]+$"))
    {
      val = map.get(inhalt.replace("$", ""));
      if (val == null)
      {
        val = inhalt;
      }
    }
    else
    {
      // Felder mit Text und Variablen
      val = VelocityTool.eval(map, inhalt, false, isHtml);
    }

    if (val instanceof com.itextpdf.text.Image)
    {
      addImage(contentByte, (com.itextpdf.text.Image) val, feld, x, y);
      return;
    }

    String stringVal = getString(val).replace("\\n", "\n").replaceAll("\r\n",
        "\n");

    boolean first = true;
    for (String textSeite : stringVal.split("(?i)\\[\\[newPage\\]\\]"))
    {
      if (!first)
      {
        doc.newPage();
        contentByte = writer.getDirectContent();
        contentByte.addTemplate(page, 0, 0);
      }
      first = false;
      // HTML Parsen
      if (isHtml)
      {
        float width;
        float height = y;
        String align;
        float xPos;
        switch (feld.getAusrichtung())
        {
          case RECHTS:
            width = x;
            xPos = 0;
            align = "right";
            break;
          case MITTE:
            width = contentByte.getPdfDocument().getPageSize().getWidth();
            xPos = x < width / 2 ? 0 : x * 2 - width;
            width = x < width / 2 ? x * 2 : (width - x) * 2;
            align = "center";
            break;
          default:
            width = contentByte.getPdfDocument().getPageSize().getWidth() - x;
            xPos = x;
            align = "left";
            break;
        }

        PdfTemplate template = contentByte.createTemplate(width, height);
        ColumnText ct = new ColumnText(template);
        ct.setSimpleColumn(0, 0, width, height);

        StringBuilder sb = new StringBuilder();
        sb.append("*{font-family:'");
        sb.append(fontName);
        sb.append("';text-align:");
        sb.append(align);
        sb.append(";font-size:");
        sb.append(feld.getFontsize());
        sb.append("pt;");
        sb.append("}");

        try
        {
          for (Element e : parseHtml(textSeite, sb.toString()))
          {
            ct.addElement(e);
          }
          if (ct.go() != ColumnText.NO_MORE_TEXT)
          {
            Logger.warn("Nicht aller Text passt auf die Seite");
          }
          contentByte.addTemplate(template, xPos, y - height);
        }
        catch (RuntimeWorkerException | SecurityException e)
        {
          String fehler = "Fehler beim Parsen des HTML-Feldes '"
              + feld.getName().split("\n")[0] + "'.";
          Logger.error(fehler, e);
          throw new ApplicationException(fehler + " " + e.getMessage());
        }
      }
      else
      {
        for (String s : textSeite.split("\n"))
        {
          Object o = null;
          // Unterschrift und QR-Code durch Bild ersetzen
          if (s.matches("^\\$?[a-zA-Z0-9_]+$"))
          {
            if (s.replace("$", "")
                .equalsIgnoreCase(RechnungVar.QRCODE_SUMME.getName()))
            {
              // QR Code nur bei Zahlungsweg "Überweisung" anzeigen
              if (map.get(RechnungVar.ZAHLUNGSWEG.getName()) != null
                  && Zahlungsweg.ÜBERWEISUNG != (int) map
                      .get(RechnungVar.ZAHLUNGSWEG.getName()))
              {
                continue;
              }

              com.itextpdf.text.Image i = com.itextpdf.text.Image
                  .getInstance(getPaymentQRCode(map), Color.BLACK);
              float sz = mm2point((Integer) Einstellungen
                  .getEinstellung(Property.QRCODESIZEINMM)) * feld.getFontsize().floatValue() / 10f;
              float offset = 0;
              switch (feld.getAusrichtung())
              {
                case RECHTS:
                  offset = sz;
                  break;
                case MITTE:
                  offset = sz / 2;
                default:
                  break;
              }
              contentByte.addImage(i, sz, 0, 0, sz, x - offset, y - sz);
              y -= sz + 3;
              continue;
            }

            // Unterschrift
            o = map.get(s.replace("$", ""));
            if (o instanceof com.itextpdf.text.Image)
            {
              addImage(contentByte, (com.itextpdf.text.Image) o, feld, x, y);
              continue;
            }
            else if (o instanceof String)
            {
              s = (String) o;
            }
          }
          contentByte.setFontAndSize(baseFont, feld.getFontsize().floatValue());
          contentByte.beginText();
          float offset = 0;
          switch (feld.getAusrichtung())
          {
            case RECHTS:
              offset = contentByte.getEffectiveStringWidth(s, true);
              break;
            case MITTE:
              offset = contentByte.getEffectiveStringWidth(s, true) / 2;
            default:
              break;
          }
          contentByte.moveText(x - offset, y);
          contentByte.showText(s);
          contentByte.endText();
          y -= feld.getFontsize().floatValue() + 3;
        }
      }
    }
  }

  ElementList parseHtml(String html, String css) throws IOException
  {
    // Eigenen FontProvider verwenden, damit die Unicode Variante der Schrift
    // verwendet wird.
    FontProvider fontProvider = new FontProvider()
    {
      @Override
      public Font getFont(String fontname, String encoding, boolean embedded,
          float size, int style, BaseColor color)
      {
        return FontFactory.getFont(fontname, BaseFont.IDENTITY_H,
            BaseFont.EMBEDDED, size, style, color);
      }

      @Override
      public boolean isRegistered(String fontname)
      {
        return FontFactory.isRegistered(fontname);
      }
    };

    // CSS
    CSSResolver cssResolver = new StyleAttrCSSResolver();
    if (css != null)
    {
      CssFile cssFile = XMLWorkerHelper.getCSS(
          new ByteArrayInputStream(css.getBytes(StandardCharsets.UTF_8)));
      cssResolver.addCss(cssFile);
    }

    // HTML
    CssAppliers cssAppliers = new CssAppliersImpl(fontProvider);
    HtmlPipelineContext htmlContext = new HtmlPipelineContext(cssAppliers);
    htmlContext.autoBookmark(false);

    // Keine Tags mit externen Resourcen erlauben
    TagProcessorFactory factory = Tags.getHtmlTagProcessorFactory();
    factory.addProcessor(new DummyTagProcessor(), Tag.IMG, Tag.LINK, Tag.OBJECT,
        Tag.META);
    htmlContext.setTagFactory(factory);

    // Keine Bilder laden
    htmlContext.setImageProvider(new AbstractImageProvider()
    {
      @Override
      public com.itextpdf.text.Image retrieve(String src)
      {
        if (src == null)
        {
          return null;
        }
        if (src.matches("(?i)^[a-z][a-z0-9+.-]*:.*") || src.startsWith("//"))
        {
          throw new SecurityException("Externe Ressource blockiert: " + src);
        }

        return null;
      }

      @Override
      public String getImageRootPath()
      {
        return null;
      }
    });

    // Pipelines
    ElementList elements = new ElementList();
    ElementHandlerPipeline end = new ElementHandlerPipeline(elements, null);
    HtmlPipeline htmlPipeline = new HtmlPipeline(htmlContext, end);
    CssResolverPipeline cssPipeline = new CssResolverPipeline(cssResolver,
        htmlPipeline);

    // XML Worker
    XMLWorker worker = new XMLWorker(cssPipeline, true);
    XMLParser p = new XMLParser(worker);
    p.parse(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
        StandardCharsets.UTF_8);

    return elements;
  }

  private float mm2point(float mm)
  {
    return mm / 0.3514598f;
  }

  private String getString(Object val)
  {
    if (val instanceof BigDecimal)
    {
      return Einstellungen.BIGDECIMALFORMAT.format(val);
    }
    if (val instanceof Double)
    {
      return Einstellungen.DECIMALFORMAT.format(val);
    }
    if (val instanceof Date)
    {
      return new JVDateFormatTTMMJJJJ().format((Date) val);
    }
    return val.toString();
  }

  private void addImage(PdfContentByte contentByte,
      com.itextpdf.text.Image image, Formularfeld feld, float x, float y)
      throws DocumentException, IOException
  {
    float height = image.getScaledHeight();
    float width = image.getScaledWidth();
    float scale = feld.getFontsize().floatValue() / 10f;
    height *= scale;
    width *= scale;
    float offset = 0;
    switch (feld.getAusrichtung())
    {
      case RECHTS:
        offset = width;
        break;
      case MITTE:
        offset = width / 2;
      default:
        break;
    }
    contentByte.addImage(image, width, 0, 0, height, x - offset, y);
  }

  public void printNeueSeite()
  {
    // Neue Seite mit Anschrift für Fenster in querem Brief
    doc.newPage();
  }

  public void printAdressfenster(String aussteller, String empfaenger)
      throws RemoteException
  {
    // Neue Seite mit Anschrift für Fenster in querem Brief
    try
    {
      doc.add(new Paragraph(" ", Reporter.getFreeSans(12)));
      doc.add(new Paragraph("\n\n\n\n\n\n", Reporter.getFreeSans(12)));
      Paragraph paragraph = new Paragraph(aussteller,
          Reporter.getFreeSansUnderline(8));
      paragraph.setIndentationLeft(40);
      doc.add(paragraph);
      paragraph = new Paragraph(empfaenger, Reporter.getFreeSans(9));
      paragraph.setIndentationLeft(40);
      doc.add(paragraph);
    }
    catch (DocumentException e)
    {
      throw new RemoteException("Fehler", e);
    }
  }

  public void printAnschreiben(Spendenbescheinigung spb, String text)
      throws RemoteException, ApplicationException
  {
    // Anschreiben drucken
    try
    {
      doc.add(new Paragraph("\n\n\n", Reporter.getFreeSans(12)));
      Mitglied m = spb.getMitglied();
      Paragraph p = null;
      if (m != null)
      {
        Map<String, Object> mmap = new MitgliedMap().getMap(m, null);
        mmap = new AllgemeineMap().getMap(mmap);
        mmap = new SpendenbescheinigungMap().getMap(spb, mmap);
        if (m.getEmail() != null)
          mmap.put("email", m.getEmail());

        p = new Paragraph(VelocityTool.eval(mmap, text),
            Reporter.getFreeSans(10));
      }
      else
      {
        p = new Paragraph(text, Reporter.getFreeSans(10));
      }
      p.setIndentationLeft(40);
      doc.add(p);
    }
    catch (DocumentException | IOException e)
    {
      throw new RemoteException("Fehler", e);
    }
  }

  @SuppressWarnings("resource")
  public void addZUGFeRD(Rechnung re, boolean mahnung) throws IOException
  {
    List<Sollbuchung> sollbs = re.getSollbuchungList();
    if (sollbs.isEmpty())
    {
      return;
    }

    String sourcePDF = f.getAbsolutePath();
    IZUGFeRDExporter ze = new ZUGFeRDExporterFromPDFA().ignorePDFAErrors()
        .load(sourcePDF).setProducer("JVerein")
        .setCreator(System.getProperty("user.name"));

    Calendar cal1 = Calendar.getInstance();
    cal1.add(Calendar.YEAR, -100);
    Calendar cal2 = Calendar.getInstance();
    for (Sollbuchung sollb : sollbs)
    {
      cal2.setTime(sollb.getDatum());
      if (cal2.after(cal1))
      {
        cal1.setTime(sollb.getDatum());
      }
    }
    Invoice invoice = new Invoice()
        // Fälligkeitsdatum
        .setDueDate(re.getFaelligkeit())
        // Lieferdatum
        .setDeliveryDate(cal1.getTime())
        // Rechnungsdatum
        .setIssueDate(re.getDatum())
        // Rechnungsnummer
        .setNumber(re.getID());

    // Rechnungssteller
    TradeParty sender = new TradeParty(
        (String) Einstellungen.getEinstellung(Property.NAME),
        StringTool.toNotNullString(
            (String) Einstellungen.getEinstellung(Property.STRASSE)),
        StringTool.toNotNullString(
            (String) Einstellungen.getEinstellung(Property.PLZ)),
        StringTool.toNotNullString(
            (String) Einstellungen.getEinstellung(Property.ORT)),
        (String) Einstellungen.getEinstellung(Property.STAAT)).addTaxID(
            (String) Einstellungen.getEinstellung(Property.STEUERNUMMER));
    if (((String) Einstellungen.getEinstellung(Property.USTID)).length() > 0)
      sender.addVATID((String) Einstellungen.getEinstellung(Property.USTID));

    if (re.getZahlungsweg().getKey() == Zahlungsweg.BASISLASTSCHRIFT)
    {
      // Mandat
      sender.addDebitDetails(new DirectDebit(re.getIBAN(), re.getMandatID()));
      // Gläubiger identifikationsnummer
      invoice.setCreditorReferenceID(
          (String) Einstellungen.getEinstellung(Property.GLAEUBIGERID));
    }
    else
    {
      sender.addBankDetails(new BankDetails(
          StringTool.toNotNullString(
              (String) Einstellungen.getEinstellung(Property.IBAN)),
          StringTool.toNotNullString(
              (String) Einstellungen.getEinstellung(Property.BIC))));
    }
    invoice.setSender(sender);

    if (mahnung)
    {
      // Bereits gezahlt
      invoice.setTotalPrepaidAmount(re.getIstSumme());
    }

    String id = re.getMitglied().getID();
    if ((Boolean) Einstellungen.getEinstellung(Property.EXTERNEMITGLIEDSNUMMER)
        && re.getMitglied().getMitgliedstyp().getID()
            .equals(Mitgliedstyp.MITGLIED))
    {
      id = re.getMitglied().getExterneMitgliedsnummer();
    }

    // Rechnungsempfänger
    invoice.setRecipient(new TradeParty(
        StringTool.toNotNullString(re.getVorname()) + " "
            + StringTool.toNotNullString(re.getName()),
        StringTool.toNotNullString(re.getStrasse()),
        StringTool.toNotNullString(re.getPlz()),
        StringTool.toNotNullString(re.getOrt()),
        re.getStaatCode() == null || re.getStaatCode().length() == 0
            ? (String) Einstellungen.getEinstellung(Property.STAAT)
            : re.getStaatCode())
                .setID(id)
                .setContact(new Contact(
                    StringTool.toNotNullString(re.getVorname()) + " "
                        + StringTool.toNotNullString(re.getName()),
                    re.getMitglied().getTelefonprivat(),
                    re.getMitglied().getEmail()))
                .setAdditionalAddress(
                    StringTool.toNotNullString(re.getAdressierungszusatz())));

    // LeitwegID
    if (re.getLeitwegID() != null && re.getLeitwegID().length() > 0)
    {
      invoice.setReferenceNumber(re.getLeitwegID());
    }

    // Sollbuchungspositionen
    for (SollbuchungPosition sp : re.getSollbuchungPositionList())
    {
      BigDecimal betrag = sp.getNettobetrag();

      invoice.addItem(new Item(new Product(sp.getZweck(), "", "LS", // LS =
                                                                    // pauschal
          sp.getSteuersatz()), betrag.abs(), new BigDecimal(betrag.signum())));
    }
    // Summe der Rechnung mit der ZUGFeRD Summe vergleichen. Da wir für die
    // Rechnung Brutto Beträge addieren, ZUGFeRD jedoch die Nettobeträge addiert
    // und erst am Ende die Steuer berechnet, kann es zu Differenzen kommen.
    // Diese fügen wir als Rundungsbetrag hinzu.
    TransactionCalculator tc = new TransactionCalculator(invoice);

    BigDecimal diff = re.getBetrag().subtract(tc.getGrandTotal());
    if (diff.signum() != 0)
    {
      invoice.setRoundingAmount(diff);
      if (diff.abs().compareTo(new BigDecimal("0.10")) > 0)
        Logger.warn(
            "Differenz zwischen ZUGFeRD Summe (Netto-Berechnung) und Rechnungssumme (Brutto-Berechnung) größer als 10ct."
                + " Füge Rundungsbetrag hinzu");
    }

    ze.setTransaction(invoice);
    ze.export(f.getAbsolutePath());
    ze.close();
  }

}
