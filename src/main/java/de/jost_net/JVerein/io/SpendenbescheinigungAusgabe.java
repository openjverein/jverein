/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * <p>
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See
 * the GNU General Public License for more details.
 * <p>
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 * <p>
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Map;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.PdfAConformanceException;
import com.itextpdf.text.pdf.PdfPCell;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Variable.AllgemeineMap;
import de.jost_net.JVerein.Variable.MitgliedMap;
import de.jost_net.JVerein.Variable.SpendenbescheinigungMap;
import de.jost_net.JVerein.Variable.SpendenbescheinigungVar;
import de.jost_net.JVerein.keys.Adressblatt;
import de.jost_net.JVerein.keys.Ausgabeart;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.keys.HerkunftSpende;
import de.jost_net.JVerein.keys.Spendenart;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Spendenbescheinigung;
import de.jost_net.JVerein.util.Datum;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.Base64;

/**
 * Action zur Generierung von Spendenbescheinigungen aus der Datenbank.<br>
 * Diese Klasse kapselt die Generierung des Standard-Formulars und wird auch bei
 * der Generierung eines Dokuments aus der Detailansicht der
 * Spendenbescheinigung heraus verwendet.
 */
public class SpendenbescheinigungAusgabe extends AbstractAusgabe
{

  private final Adressblatt adressblatt;

  private final String text;

  private FileOutputStream fos;

  private Reporter rpt;

  public SpendenbescheinigungAusgabe(String text, Adressblatt adressblatt)
  {
    this.adressblatt = adressblatt;
    this.text = text;
  }

  @Override
  public void aufbereiten(ArrayList<? extends DBObject> list, Ausgabeart art,
      String betreff, String text, boolean pdfa, boolean encrypt,
      boolean versanddatum) throws IOException, ApplicationException,
      PdfAConformanceException, DocumentException
  {
    GregorianCalendar gc = new GregorianCalendar();
    boolean standard = false;
    boolean individuell = false;
    for (DBObject o : list)
    {
      Spendenbescheinigung spb = (Spendenbescheinigung) o;
      if (spb.getBescheinigungsdatum() == null)
      {
        throw new ApplicationException("Datum der Spendenbescheinigung fehlt.");
      }
      if (spb.getSpendedatum() == null)
      {
        throw new ApplicationException("Spendendatum der Spendenbescheinigung fehlt.");
      }
      List<Buchung> buchungen = spb.getBuchungen();
      if (spb.getBetrag() == null)
      {
        throw new ApplicationException("Betrag der Spendenbescheinigung fehlt.");
      }
      gc.setTime(spb.getBescheinigungsdatum());
      Formular spendeformular = spb.getFormular();
      if (spendeformular == null && (gc.get(GregorianCalendar.YEAR) <= 2013))
      {
        throw new ApplicationException(
            "Standard Spendenbescheinigungen vor 2014 werden nicht mehr unterstützt!");
      }
      if (spendeformular == null)
      {
        standard = true;
        if (spb.getSpendenart() == Spendenart.GELDSPENDE && (buchungen == null || buchungen.isEmpty()))
        {
          throw new ApplicationException("Der Spendenbescheinigung ist keine Buchung zugeordnet.");
        }
      }
      else
      {
        individuell = true;
      }
      if (individuell && standard && art == Ausgabeart.PDF)
      {
        throw new ApplicationException(
            "PDF mit Standard und individuellen Spendenbescheinigungen wird nicht unterstützt!");
      }
      if (buchungen != null && buchungen.size() > 1
          && getBooleanEinstellung(Property.SPENDENBESCHEINIGUNGPRINTBUCHUNGSART))
      {
        for (Buchung buchung : buchungen)
        {
          if (buchung.getBuchungsart() == null)
          {
            throw new ApplicationException("Bei einer Buchung der Spendenbescheinigung fehlt die Buchungsart.");
          }
        }
      }
    }
    super.aufbereiten(list, art, betreff, text, pdfa, encrypt, versanddatum);
  }

  @Override
  protected void pruefeVorAusgabe(ArrayList<? extends DBObject> list)
      throws RemoteException, ApplicationException
  {
    for (DBObject object : list)
    {
      if (((Spendenbescheinigung) object).getFormular() == null)
      {
        getSpendenbescheinigungDatum(Property.BESCHEIDDATUM, "Bescheiddatum");
        pruefeVeranlagungszeitraum();
        pruefeStandardformularEinstellungen();
        return;
      }
    }
    if (!list.isEmpty())
    {
      pruefeVeranlagungszeitraum();
    }
  }

  /**
   * Generierung des Standard-Dokumentes zu verwenden für Spendenbescheinigungen
   * ab 01.01.2014
   * 
   * @param spb
   *          Die Spendenbescheinigung aus der Datenbank
   * @param file
   *          Datei, in die das Dokument geschrieben werden soll
   * @param adressblatt Art des zusätzlichen Adressblatts
   * @throws IOException bei Datei- oder Datenzugriffsfehlern
   * @throws DocumentException bei Fehlern beim Erstellen des PDF-Dokuments
   * @throws ApplicationException wenn benötigte Einstellungen fehlen
   */
  private void generiereSpendenbescheinigungStandardAb2014(
      Spendenbescheinigung spb, File file, Adressblatt adressblatt)
      throws IOException, DocumentException, ApplicationException
  {
    Date bescheiddatum = getSpendenbescheinigungDatum(Property.BESCHEIDDATUM, "Bescheiddatum");
    String bescheiddatumFormatiert = Datum.formatDate(bescheiddatum);
    boolean vorlaeufig = getBooleanEinstellung(Property.VORLAEUFIG);
    Date veranlagungVon = null;
    Date veranlagungBis = null;
    if (!vorlaeufig)
    {
      veranlagungVon = getSpendenbescheinigungDatum(Property.VERANLAGUNGVON, "Veranlagung von");
      veranlagungBis = getSpendenbescheinigungDatum(Property.VERANLAGUNGBIS, "Veranlagung bis");
    }
    pruefeStandardformularEinstellungen();
    if (fos == null)
    {
      fos = new FileOutputStream(file);
    }
    Map<String, Object> map = new SpendenbescheinigungMap().getMap(spb, null);
    map = new AllgemeineMap().getMap(map);
    boolean isSammelbestaetigung = spb.isSammelbestaetigung();
    if (rpt == null)
    {
      rpt = new Reporter(fos, 80, 50, 30, 20, true);
    }
    else
    {
      rpt.newPage();
    }

    // Aussteller, kein Header
    rpt.addHeaderColumn("", Element.ALIGN_CENTER, 100, BaseColor.LIGHT_GRAY);
    rpt.createHeader();
    rpt.addColumn(
        "Aussteller (Bezeichnung und Anschrift der steuerbegünstigten Einrichtung)"
            + "\n\n" + getAussteller() + "\n ",
        Element.ALIGN_LEFT, (BaseColor) null);
    rpt.closeTable();

    rpt.add(new Paragraph(" ", Reporter.getFreeSans(4)));
    if (isSammelbestaetigung)
    {
      rpt.add("Sammelbestätigung über "
          + map.get(SpendenbescheinigungVar.SPENDEART.getName()), 9);
    }
    else
    {
      rpt.add("Bestätigung über "
          + map.get(SpendenbescheinigungVar.SPENDEART.getName()), 9);
    }
    rpt.addLight(
        "im Sinne des § 10b des Einkommenssteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des "
            + "Körperschaftssteuergesetzes bezeichneten Körperschaften, Personenvereinigungen "
            + "oder Vermögensmassen\n",
        8);

    // Name und Anschrift, kein Header
    rpt.addHeaderColumn("", Element.ALIGN_CENTER, 100, BaseColor.LIGHT_GRAY);
    rpt.createHeader();
    rpt.addColumn(
        "Name und Anschrift des Zuwendenden\n\n"
            + map.get(SpendenbescheinigungVar.EMPFAENGER.getName()),
        Element.ALIGN_LEFT, (BaseColor) null);
    rpt.closeTable();

    // Betrag und Tag der Zuwendung, kein Header
    rpt.addHeaderColumn("", Element.ALIGN_CENTER, 100, BaseColor.LIGHT_GRAY);
    rpt.addHeaderColumn("", Element.ALIGN_CENTER, 150, BaseColor.LIGHT_GRAY);
    if (!isSammelbestaetigung)
    {
      rpt.addHeaderColumn("", Element.ALIGN_CENTER, 50, BaseColor.LIGHT_GRAY);
    }
    else
    {
      rpt.addHeaderColumn("", Element.ALIGN_CENTER, 100, BaseColor.LIGHT_GRAY);
    }
    rpt.createHeader();
    if (spb.getSpendenart() == Spendenart.SACHSPENDE)
    {
      rpt.addColumn(
          "Wert der Zuwendung -in Ziffern-\n" + "-"
              + map.get(SpendenbescheinigungVar.BETRAG.getName()) + "-",
          Element.ALIGN_CENTER, (BaseColor) null);
    }
    else
    {
      rpt.addColumn(
          "Betrag der Zuwendung -in Ziffern-\n" + "-"
              + map.get(SpendenbescheinigungVar.BETRAG.getName()) + "-",
          Element.ALIGN_CENTER, (BaseColor) null);
    }
    rpt.addColumn("-in Buchstaben-\n"
        + map.get(SpendenbescheinigungVar.BETRAGINWORTEN.getName()),
        Element.ALIGN_CENTER, (BaseColor) null);
    if (!isSammelbestaetigung)
    {
      rpt.addColumn(
          "Tag der Zuwendung\n"
              + map.get(SpendenbescheinigungVar.SPENDEDATUM.getName()),
          Element.ALIGN_LEFT, (BaseColor) null);
    }
    else
    {
      rpt.addColumn("Zeitraum der Sammelbestätigung\n"
          + map.get(SpendenbescheinigungVar.SPENDENZEITRAUM.getName()),
          Element.ALIGN_LEFT, (BaseColor) null);
    }
    rpt.closeTable();

    if (spb.getSpendenart() == Spendenart.SACHSPENDE)
    {
      rpt.addHeaderColumn("", Element.ALIGN_CENTER, 100, BaseColor.LIGHT_GRAY);
      rpt.createHeader();
      rpt.addColumn(
          "Genaue Bezeichnung der Sachzuwendung mit Alter, Zustand, Kaufpreis usw.\n\n"
              + spb.getBezeichnungSachzuwendung(),
          Element.ALIGN_LEFT, (BaseColor) null);
      rpt.closeTable();

      Paragraph p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      if (spb.getHerkunftSpende() == HerkunftSpende.BETRIEBSVERMOEGEN)
        p.add(new Chunk((char) 53,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // X
      else
        p.add(new Chunk((char) 113,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // box leer
      p.add(
          "     Die Sachzuwendung stammt nach den Angaben des Zuwendenden aus dem Betriebsvermögen. "
              + "Die Zuwendung wurde mit dem Wert der Entnahme (ggf. mit dem niedrigeren gemeinen "
              + "Wert) und nach der Umsatzsteuer, die auf die Entnahme entfällt, bewertet.\n");
      rpt.add(p);

      p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      if (spb.getHerkunftSpende() == HerkunftSpende.PRIVATVERMOEGEN)
        p.add(new Chunk((char) 53,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // X
      else
        p.add(new Chunk((char) 113,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // box leer
      p.add(
          "     Die Sachzuwendung stammt nach den Angaben des Zuwendenden aus dem Privatvermögen.\n");
      rpt.add(p);

      p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      if (spb.getHerkunftSpende() == HerkunftSpende.KEINEANGABEN)
        p.add(new Chunk((char) 53,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // X
      else
        p.add(new Chunk((char) 113,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // box leer
      p.add(
          "     Der Zuwendende hat trotz Aufforderung keine Angaben zur Herkunft der Sachzuwendung gemacht.\n");
      rpt.add(p);

      p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      if (spb.getUnterlagenWertermittlung())
        p.add(new Chunk((char) 53,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // X
      else
        p.add(new Chunk((char) 113,
            FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // box leer
      p.add(
          "     Geeignete Unterlagen, die zur Wertermittlung gedient haben, z. B. Rechnung, Gutachten, liegen vor.\n");
      rpt.add(p);
    }

    /*
     * Bei Sammelbestätigungen ist der Verweis auf Verzicht in der Anlage
     * vermerkt
     */
    char verzichtJa = (char) 113; // box leer
    char verzichtNein = (char) 53; // X

    if (!isSammelbestaetigung && spb.getSpendenart() != Spendenart.SACHSPENDE)
    {
      if (spb.getBuchungen().get(0).getVerzicht())
      {
        verzichtJa = (char) 53; // X
        verzichtNein = (char) 113; // box leer
      }
      Paragraph p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_LEFT);
      p.add(new Chunk(
          "Es handelt sich um den Verzicht auf Erstattung von Aufwendungen "));
      p.add(new Chunk(" Ja ", Reporter.getFreeSansBold(8)));
      p.add(new Chunk(verzichtJa,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8)));
      p.add(new Chunk("   Nein ", Reporter.getFreeSansBold(8)));
      p.add(new Chunk(verzichtNein,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8)));
      p.add(new Chunk("\n\n"));
      rpt.add(p);
    }
    else
    {
      rpt.add(new Paragraph(" ", Reporter.getFreeSans(8)));
    }
    String txt;
    Paragraph p = new Paragraph();
    p.setFont(Reporter.getFreeSans(8));
    p.setAlignment(Element.ALIGN_JUSTIFIED);
    p.setFirstLineIndent((float) -17.5);
    p.setIndentationLeft((float) 17.5);
    p.setMultipliedLeading(1.5f);
    if (vorlaeufig)
    {
      // Verein neu gegründet, hat noch keinen Bescheid
      txt = """
               Wir sind wegen \
          Förderung (Angabe des begünstigten Zweck / der begünstigten Zwecke) ...............
          nach dem Freistellungsbescheid bzw. nach der Anlage zum Körperschaftssteuerbescheid \
          des Finanzamtes ..........
          , StNr. ..........\
          , vom ...........\
           für den letzten Veranlagungszeitraum ........\
           nach § 5 Abs. 1 Nr. 9 des Körperschaftsteuergesetzes von der Körperschaftsteuer und nach \
          § 3 Nr. 6 des Gewerbesteuergesetzes von der Gewerbesteuer befreit.
          \s""";
      p.add(new Chunk((char) 113,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // box leer
      p.add(txt);
      rpt.add(p);

      txt = "     Die Einhaltung der satzungsgemäßen Voraussetzungen nach den §§ 51, 59, 60 und 61 "
          + "AO wurde vom Finanzamt "
          + Einstellungen.getEinstellung(Property.FINANZAMT)
          + ", StNr. "
          + Einstellungen.getEinstellung(Property.STEUERNUMMER)
          + ", mit Bescheid vom "
          + bescheiddatumFormatiert
          + " nach § 60a AO gesondert festgestellt. Wir fördern nach unserer Satzung "
          + Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)
          + ".";
      p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      p.add(new Chunk((char) 53,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // X
    }
    else
    {
      // Verein existiert und hat einen Bescheid bekommen
      txt = "     Wir sind wegen "
          + Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)
          + " nach dem Freistellungsbescheid bzw. nach der Anlage zum Körperschaftssteuerbescheid "
          + "des Finanzamtes "
          + Einstellungen.getEinstellung(Property.FINANZAMT)
          + ", StNr. "
          + Einstellungen.getEinstellung(Property.STEUERNUMMER)
          + ", vom "
          + bescheiddatumFormatiert
          + " für den letzten Veranlagungszeitraum "
          + Datum.getJahr(veranlagungVon)
          + " bis "
          + Datum.getJahr(veranlagungBis)
          + " nach § 5 Abs. 1 Nr. 9 des Körperschaftsteuergesetzes von der Körperschaftsteuer und nach "
          + "§ 3 Nr. 6 des Gewerbesteuergesetzes von der Gewerbesteuer befreit.\n ";
      p.add(new Chunk((char) 53,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // X
      p.add(txt);
      rpt.add(p);
      txt = "     Die Einhaltung der satzungsgemäßen Voraussetzungen nach den §§ 51, 59, 60 und 61 "
          + "AO wurde vom Finanzamt ..........\n" + ", StNr. ..........."
          + ", mit Bescheid vom ............"
          + " nach § 60a AO gesondert festgestellt. Wir fördern nach unserer Satzung "
          + "(Angabe des begünstigten Zweck / der begünstigten Zwecke) ............. .";
      p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      p.add(new Chunk((char) 113,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8))); // box leer

    }
    p.add(txt);
    rpt.add(p);

    // Rahmen über Unterschrift
    PdfPCell cell = new PdfPCell();
    p = new Paragraph();
    p.setFont(Reporter.getFreeSans(8));
    p.setAlignment(Element.ALIGN_LEFT);
    p.setMultipliedLeading(1.5f);
    p.add(new Chunk("Es wird bestätigt, dass die Zuwendung nur zur "
        + Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)
        + " verwendet wird.\n  "));
    cell.addElement(p);

    if (spb.getSpendenart() != Spendenart.SACHSPENDE)
    {
      p = new Paragraph();
      p.setFont(Reporter.getFreeSansBold(8));
      p.setAlignment(Element.ALIGN_LEFT);
      p.setMultipliedLeading(1.5f);
      p.add(new Chunk(
          "Nur für steuerbegünstigte Einrichtungen, bei denen die Mitgliedsbeiträge "
              + "steuerlich nicht abziehbar sind:\n"));
      cell.addElement(p);

      p = new Paragraph();
      p.setFont(Reporter.getFreeSans(8));
      p.setAlignment(Element.ALIGN_JUSTIFIED);
      p.setFirstLineIndent((float) -17.5);
      p.setIndentationLeft((float) 17.5);
      p.setMultipliedLeading(1.5f);
      char mitgliedBetraege = (char) 113; // box leer
      if (!getBooleanEinstellung(Property.MITGLIEDSBETRAEGE))
      {
        mitgliedBetraege = (char) 53; // X
      }
      p.add(new Chunk(mitgliedBetraege,
          FontFactory.getFont(FontFactory.ZAPFDINGBATS, 8)));
      p.add(new Chunk(
          "   Es wird bestätigt, dass es sich nicht um einen Mitgliedsbeitrag handelt, "
              + "dessen Abzug nach § 10b Abs. 1 des Einkommensteuergesetzes ausgeschlossen ist."));
      cell.addElement(p);
    }

    rpt.add(new Paragraph(" ", Reporter.getFreeSans(8)));
    rpt.addHeaderColumn("", Element.ALIGN_CENTER, 100, BaseColor.LIGHT_GRAY);
    rpt.createHeader();
    rpt.addColumn(cell);
    rpt.closeTable();

    if (isSammelbestaetigung)
    {
      rpt.add(new Paragraph(" ", Reporter.getFreeSans(6)));
      rpt.addLight(
          "Es wird bestätigt, dass über die in der Gesamtsumme enthaltenen Zuwendungen keine weiteren Bestätigungen, weder formelle Zuwendungsbestätigungen noch Beitragsquittungen oder ähnliches ausgestellt wurden und werden.\n",
          8);
      rpt.addLight(
          "\nOb es sich um den Verzicht auf Erstattung von Aufwendungen handelt, ist der Anlage zur Sammelbestätigung zu entnehmen.",
          8);
    }

    boolean unterschriftDrucken = false;
    String unterschrift = (String) Einstellungen
        .getEinstellung(Property.UNTERSCHRIFT);
    if (getBooleanEinstellung(Property.UNTERSCHRIFTDRUCKEN)
        && unterschrift != null && !unterschrift.isBlank()
        && spb.isEchteGeldspende())
    {
      unterschriftDrucken = true;
    }

    if (unterschriftDrucken)
    {
      rpt.add("\n", 8);
      rpt.add(Base64.decode(unterschrift), 400, 55, 0);
    }
    else
    {
      rpt.add("\n\n\n\n", 8);
    }
    rpt.add(
        "\n" + Einstellungen.getEinstellung(Property.ORT) + ", "
            + Datum.formatDate(spb.getBescheinigungsdatum()),
        9);

    rpt.addLight(
        "..............................................................................."
            + "...............................................................................\n"
            + "(Ort, Datum und Unterschrift des Zuwendungsempfängers)",
        8);

    if (unterschriftDrucken)
    {
      rpt.addLight(
          "\nDie maschinelle Erstellung der Zuwendungsbestätigung wurde dem "
              + "zuständigen Finanzamt "
              + Einstellungen.getEinstellung(Property.FINANZAMT)
              + " angezeigt.",
          8);
    }

    rpt.add("\nHinweis:", 8);
    rpt.addLight(
        """
            Wer vorsätzlich oder grob fahrlässig eine unrichtige Zuwendungsbestätigung erstellt \
            oder veranlasst, dass Zuwendungen nicht zu den in der Zuwendungsbestätigung \
            angegebenen steuerbegünstigten Zwecken verwendet werden, haftet für die entgangene \
            Steuer (§ 10b Absatz 4 EStG, § 9 Absatz 3 KStG, § 9 Nummer 5 GewStG).
            
            Diese Bestätigung wird nicht als Nachweis für die steuerliche Berücksichtigung der \
            Zuwendung anerkannt, wenn das Datum des Freistellungsbescheides länger als 5 Jahre \
            bzw. das Datum der Feststellung der Einhaltung der satzungsmäßigen Voraussetzungen \
            nach § 60a Abs. 1 AO länger als 3 Jahre seit Ausstellung des Bescheides zurückliegt \
            (§ 63 Abs. 5 AO).""",
        7);

    /* Es sind mehrere Spenden für diese Spendenbescheinigung vorhanden */
    if (isSammelbestaetigung)
    {
      List<Buchung> buchungen = spb.getBuchungen();

      rpt.newPage();
      rpt.add(getAussteller(), 10);
      rpt.add(new Paragraph(" ", Reporter.getFreeSans(12)));
      rpt.add("\n", 12);
      rpt.add("Anlage zur Sammelbestätigung vom " + map
          .get(SpendenbescheinigungVar.BESCHEINIGUNGDATUM.getName()), 8);
      rpt.add("für den Zeitraum vom "
          + map.get(SpendenbescheinigungVar.SPENDENZEITRAUM.getName()),
          8);

      rpt.add(new Paragraph(" ", Reporter.getFreeSans(12)));

      /* Kopfzeile */
      rpt.addHeaderColumn("Datum der\nZuwendung", Element.ALIGN_LEFT, 150,
          BaseColor.LIGHT_GRAY);
      rpt.addHeaderColumn("Art der\nZuwendung", Element.ALIGN_LEFT, 400,
          BaseColor.LIGHT_GRAY);
      rpt.addHeaderColumn("Verzicht auf die\nErstattung von Aufwendungen",
          Element.ALIGN_LEFT, 300, BaseColor.LIGHT_GRAY);
      rpt.addHeaderColumn("Betrag", Element.ALIGN_RIGHT, 150,
          BaseColor.LIGHT_GRAY);
      rpt.createHeader();

      boolean printBuchungsart = getBooleanEinstellung(Property.SPENDENBESCHEINIGUNGPRINTBUCHUNGSART);

      /* Buchungszeilen */
      for (Buchung buchung : buchungen)
      {
        rpt.addColumn(buchung.getDatum(), Element.ALIGN_RIGHT);
        String verwendung;
        if (printBuchungsart)
        {
          verwendung = buchung.getBuchungsart().getBezeichnung();
        }
        else
        {
          verwendung = buchung.getZweck();
        }
        rpt.addColumn(verwendung, Element.ALIGN_LEFT);
        String verzicht;
        if (buchung.getVerzicht())
        {
          verzicht = "ja";
        }
        else
        {
          verzicht = "nein";
        }
        rpt.addColumn(verzicht, Element.ALIGN_CENTER);
        rpt.addColumn(buchung.getBetrag());
      }

      /* Summenzeile */
      rpt.addColumn("Gesamtsumme", Element.ALIGN_LEFT, BaseColor.LIGHT_GRAY);
      rpt.addColumn("", Element.ALIGN_LEFT, BaseColor.LIGHT_GRAY);
      rpt.addColumn("", Element.ALIGN_LEFT, BaseColor.LIGHT_GRAY);
      rpt.addColumn(spb.getBetrag());

      rpt.closeTable();
    }

    if (adressblatt != Adressblatt.OHNE_ADRESSBLATT)
    {
      // Neue Seite für Anschrift in Fenster in querformatigem Brief
      // oder für Anschreiben
      rpt.newPage();
    }

    if (adressblatt == Adressblatt.MIT_ADRESSE
        || adressblatt == Adressblatt.MIT_ADRESSE_ANSCHREIBEN)
    {
      // Anschrift für Fenster in querformatigem Brief
      rpt.add("\n\n\n\n\n\n", 11);
      rpt.addUnderline(getAussteller(), 8);
      rpt.addLight(
          (String) map.get(SpendenbescheinigungVar.EMPFAENGER.getName()), 10);
    }

    if (adressblatt == Adressblatt.MIT_ANSCHREIBEN
        || adressblatt == Adressblatt.MIT_ADRESSE_ANSCHREIBEN)
    {
      // Anschreiben
      rpt.add("\n\n\n", 12);
      Mitglied m = spb.getMitglied();
      if (m != null)
      {
        Map<String, Object> mmap = new MitgliedMap().getMap(m, null);
        mmap = new AllgemeineMap().getMap(mmap);
        mmap = new SpendenbescheinigungMap().getMap(spb, mmap);
        if (m.getEmail() != null)
          map.put("email", m.getEmail());

        rpt.addLight(VelocityTool.eval(mmap, text), 10);

      }
      else
      {
        rpt.addLight(text, 10);
      }
    }
  }

  private String getAussteller() throws RemoteException
  {
    return Einstellungen.getEinstellung(Property.NAME) + ", "
        + Einstellungen.getEinstellung(Property.STRASSE) + ", "
        + Einstellungen.getEinstellung(Property.PLZ) + " "
        + Einstellungen.getEinstellung(Property.ORT);
  }

  private boolean getBooleanEinstellung(Property property) throws RemoteException
  {
    return Boolean.TRUE.equals(Einstellungen.getEinstellung(property));
  }

  private Date getSpendenbescheinigungDatum(Property property, String bezeichnung)
      throws RemoteException, ApplicationException
  {
    Date datum = (Date) Einstellungen.getEinstellung(property);
    if (datum == null)
    {
      throw new ApplicationException("Einstellung \"" + bezeichnung
          + "\" fehlt! Bitte unter Administration->Einstellungen->Spendenbescheinigungen eintragen.");
    }
    return datum;
  }

  private void pruefeVeranlagungszeitraum() throws RemoteException, ApplicationException
  {
    if (!getBooleanEinstellung(Property.VORLAEUFIG))
    {
      getSpendenbescheinigungDatum(Property.VERANLAGUNGVON, "Veranlagung von");
      getSpendenbescheinigungDatum(Property.VERANLAGUNGBIS, "Veranlagung bis");
    }
  }

  private void pruefeEinstellung(Property property, String bezeichnung, String bereich)
      throws RemoteException, ApplicationException
  {
    String wert = (String) Einstellungen.getEinstellung(property);
    if (wert == null || wert.isBlank() || (property == Property.NAME && property.getDefault().equals(wert)))
    {
      throw new ApplicationException("Einstellung \"" + bezeichnung
          + "\" fehlt! Bitte unter Administration->Einstellungen->" + bereich + " eintragen.");
    }
  }

  private void pruefeStandardformularEinstellungen() throws RemoteException, ApplicationException
  {
    pruefeEinstellung(Property.FINANZAMT, "Finanzamt", "Spendenbescheinigungen");
    pruefeEinstellung(Property.STEUERNUMMER, "Steuernummer", "Spendenbescheinigungen");
    pruefeEinstellung(Property.BEGUENSTIGTERZWECK, "Begünstigter Zweck", "Spendenbescheinigungen");
    pruefeEinstellung(Property.NAME, "Name", "Allgemein");
    pruefeEinstellung(Property.STRASSE, "Straße", "Allgemein");
    pruefeEinstellung(Property.PLZ, "PLZ", "Allgemein");
    pruefeEinstellung(Property.ORT, "Ort", "Allgemein");
  }

  @Override
  protected String getZipDateiname(DBObject object) throws RemoteException
  {
    // MITGLIED-ID#ART#ART-ID#MAILADRESSE#DATEINAME.pdf
    Spendenbescheinigung spb = (Spendenbescheinigung) object;
    return spb.getMitgliedID() + "#spendenbescheinigung#" + spb.getID() + "#"
        + (spb.getMitglied() == null ? " " : spb.getMitglied().getEmail())
        + "#Spendenbescheinigung";
  }

  @Override
  protected Map<String, Object> getMap(DBObject object) throws RemoteException
  {
    Spendenbescheinigung spb = (Spendenbescheinigung) object;
    Map<String, Object> map = new SpendenbescheinigungMap().getMap(spb, null);
    map = new AllgemeineMap().getMap(map);
    if (spb.getMitglied() != null)
      map = new MitgliedMap().getMap(spb.getMitglied(), map);
    return map;
  }

  @Override
  protected String getDateiname(DBObject object) throws RemoteException, ApplicationException
  {
    if (object != null)
    {
      pruefeVeranlagungszeitraum();
      return VorlageUtil
          .getName(VorlageTyp.SPENDENBESCHEINIGUNG_MITGLIED_DATEINAME, object);
    }
    else
    {
      return VorlageUtil.getName(VorlageTyp.SPENDENBESCHEINIGUNG_DATEINAME);
    }
  }

  @Override
  protected Formular getFormular(DBObject object) throws RemoteException
  {
    return ((Spendenbescheinigung) object).getFormular();
  }

  @Override
  protected void createPDF(Formular formular, FormularAufbereitung aufbereitung,
      File file, DBObject object)
      throws IOException, DocumentException, ApplicationException
  {
    if (formular == null)
    {
      generiereSpendenbescheinigungStandardAb2014((Spendenbescheinigung) object,
          file, adressblatt);
    }
    else
    {
      super.createPDF(formular, aufbereitung, file, object);

      if (adressblatt != Adressblatt.OHNE_ADRESSBLATT)
      {
        // Neue Seite für Anschrift in Fenster in querformatigem Brief
        // oder für Anschreiben
        aufbereitung.printNeueSeite();
      }
      // Brieffenster drucken bei Spendenbescheinigung
      if (adressblatt == Adressblatt.MIT_ADRESSE
          || adressblatt == Adressblatt.MIT_ADRESSE_ANSCHREIBEN)
      {
        aufbereitung.printAdressfenster(getAussteller(), (String) getMap(object)
            .get(SpendenbescheinigungVar.EMPFAENGER.getName()));
      }
      // Anschreiben drucken
      if (adressblatt == Adressblatt.MIT_ANSCHREIBEN
          || adressblatt == Adressblatt.MIT_ADRESSE_ANSCHREIBEN)
      {
        aufbereitung.printAnschreiben((Spendenbescheinigung) object, text);
      }
    }
  }

  @Override
  protected void closeDocument(FormularAufbereitung formularaufbereitung,
      DBObject object) throws IOException, DocumentException
  {
    if (rpt == null)
    {
      super.closeDocument(formularaufbereitung, object);
    }
    else
    {
      rpt.close();
      fos.close();
      rpt = null;
      fos = null;
    }
  }
}
