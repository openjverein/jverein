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

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.rmi.RemoteException;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import org.kapott.hbci.GV.SepaUtil;
import org.kapott.hbci.GV.generators.ISEPAGenerator;
import org.kapott.hbci.GV.generators.SEPAGeneratorFactory;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Element;
import com.itextpdf.text.Paragraph;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Variable.AbrechnungsParameterMap;
import de.jost_net.JVerein.Variable.AllgemeineMap;
import de.jost_net.JVerein.Variable.MitgliedMap;
import de.jost_net.JVerein.Variable.RechnungMap;
import de.jost_net.JVerein.Variable.ZusatzbetragMap;
import de.jost_net.JVerein.io.Adressbuch.Adressaufbereitung;
import de.jost_net.JVerein.keys.Abrechnungsausgabe;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.keys.HerkunftSpende;
import de.jost_net.JVerein.keys.IntervallZusatzzahlung;
import de.jost_net.JVerein.keys.Zahlungsrhythmus;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Beitragsgruppe;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.SekundaereBeitragsgruppe;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.rmi.ZusatzbetragAbrechnungslauf;
import de.jost_net.JVerein.server.MitgliedUtils;
import de.jost_net.JVerein.util.AbrechnungslaufUtil;
import de.jost_net.JVerein.util.Datum;
import de.jost_net.JVerein.util.JVDateFormatDATETIME;
import de.jost_net.JVerein.util.SplitbuchungUtil;
import de.jost_net.JVerein.util.StringTool;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.hbci.HBCIProperties;
import de.willuhn.jameica.hbci.messaging.ImportMessage;
import de.willuhn.jameica.hbci.rmi.SepaLastSequenceType;
import de.willuhn.jameica.hbci.rmi.SepaLastType;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastBuchung;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.BackgroundTask;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class AbrechnungSEPA extends SEPASupport
{
  private int counter = 0;

  private BackgroundTask interrupt;

  private File pdfDatei = null;

  // Die in Hibiscus angelegte Sammellastschrift
  private SepaSammelLastschrift hibiscusAuftrag = null;

  public interface AbrechnungCallback
  {
    void confirm(Abrechnungslauf abrechnungslauf) throws Exception;
  }

  /**
   * Führt die Abrechnung in einer Datenbank-Transaktion aus. Läuft bereits eine
   * Transaktion, wird diese mitbenutzt und hier abgeschlossen oder
   * zurückgenommen. Schlägt die Abrechnung fehl oder wird sie abgebrochen,
   * werden die Änderungen in der JVerein-Datenbank zurückgenommen und ein schon
   * angelegter Hibiscus-Auftrag wieder gelöscht. Schon geschriebene Dateien
   * (SEPA, PDF) bleiben bestehen. Für jede Abrechnung ist eine neue Instanz zu
   * verwenden.
   *
   * @param param
   *          Parameter der Abrechnung
   * @param monitor
   *          erhält Fortschritt und Meldungen
   * @param task
   *          wird gefragt, ob die Abrechnung abgebrochen werden soll. Darf null
   *          sein; dann lässt sich die Abrechnung nicht abbrechen.
   * @throws ApplicationException
   *           wenn die Abrechnung fehlschlägt oder abgebrochen wird
   */
  public void abrechnen(AbrechnungSEPAParam param, ProgressMonitor monitor,
      BackgroundTask task, AbrechnungCallback callback)
      throws ApplicationException
  {
    try
    {
      DBTransaction.starten();
      Abrechnungslauf abrl = doAbrechnungSEPA(param, monitor, task);

      // Aufrufer zeigt die Vorschau und wirft bei Abbruch eine Exception
      if (callback != null)
      {
        callback.confirm(abrl);
      }

      monitor.setStatusText("Erstelle Ausgaben");
      erstelleAusgaben(param, monitor, abrl);

      monitor.setPercentComplete(100);
      monitor.setStatus(ProgressMonitor.STATUS_DONE);
      monitor.setStatusText("Abrechnung durchgeführt" + param.getText());

      DBTransaction.commit();
    }
    catch (ApplicationException | OperationCanceledException e)
    {
      DBTransaction.rollback();
      loescheHibiscusAuftrag(monitor);
      throw e;
    }
    catch (Exception e)
    {
      DBTransaction.rollback();
      loescheHibiscusAuftrag(monitor);
      Logger.error("Fehler beim Abrechnungslauf", e);
      throw new ApplicationException(
          "Fehler beim Abrechnungslauf: " + e.getMessage(), e);
    }
  }

  /**
   * @return die PDF-Datei mit den Lastschriften, wenn die Abrechnung eine
   *         erstellt hat, sonst null
   */
  public File getPdfDatei()
  {
    return pdfDatei;
  }

  /**
   * Löscht die für diese Abrechnung in Hibiscus angelegte Sammellastschrift
   * wieder. Hibiscus hat sie schon festgeschrieben, sie bliebe sonst ohne
   * Abrechnungslauf stehen.
   */
  private void loescheHibiscusAuftrag(ProgressMonitor monitor)
  {
    if (hibiscusAuftrag == null)
    {
      return;
    }
    try
    {
      AbrechnungslaufUtil.loescheAuftrag(hibiscusAuftrag);
    }
    catch (Exception e)
    {
      Logger.error("Hibiscus-Auftrag kann nicht gelöscht werden", e);
      monitor.log("Der in Hibiscus angelegte Auftrag konnte nicht gelöscht "
          + "werden. Bitte löschen Sie ihn dort von Hand.");
    }
    hibiscusAuftrag = null;
  }

  private boolean isInterrupted()
  {
    return interrupt != null && interrupt.isInterrupted();
  }

  private Abrechnungslauf doAbrechnungSEPA(AbrechnungSEPAParam param,
      ProgressMonitor monitor, BackgroundTask backgroundTask) throws Exception
  {
    interrupt = backgroundTask;

    Abrechnungslauf abrl = getAbrechnungslauf(param);

    Konto konto = getKonto();

    // Mitgliedsbeiträge abrechnen
    List<Sollbuchung> sollbuchungen = abrechnenMitglieder(param, abrl, konto,
        monitor);

    // Zusatzbeträge abrechnen
    if (param.zusatzbetraege || param.zusatzbetraegeList != null)
    {
      sollbuchungen.addAll(abbuchenZusatzbetraege(param, abrl, monitor));
    }

    // Sollbuchungen zusammenfassen
    if (param.sollbuchungenzusammenfassen)
    {
      sollbuchungen = sollbuchungenZusammenfassen(sollbuchungen, monitor);
    }

    // Rechnungen erstellen
    if (param.rechnung)
    {
      erstelleRechnungen(sollbuchungen, param, monitor);
    }

    // Istbuchungen erstellen
    erstelleIstbuchungen(sollbuchungen, abrl, konto, param, monitor);

    // Lastschriften erstellen
    BigDecimal summelastschriften = erstelleLastschriften(sollbuchungen, abrl,
        param.kompakteabbuchung, monitor);

    // 8. Eine gemeinsame Gegenbuchung
    if (summelastschriften.signum() != 0)
    {
      erstelleGegenbuchung(abrl, konto, param, summelastschriften.negate());
    }
    monitor.setStatusText(counter + " abgerechnete Fälle");

    return abrl;
  }

  private List<Sollbuchung> sollbuchungenZusammenfassen(
      List<Sollbuchung> sollbuchungen, ProgressMonitor monitor) throws Exception
  {
    monitor.setStatusText("Fasse Sollbuchungen zusammen");

    Map<String, List<Sollbuchung>> gruppen = new LinkedHashMap<>();

    for (Sollbuchung sb : sollbuchungen)
    {
      String key = sb.getZahlungsweg() + "|" + sb.getMitglied().getID() + "|"
          + sb.getZahlerId();

      gruppen.computeIfAbsent(key, k -> new ArrayList<>()).add(sb);
    }
    List<Sollbuchung> ergebnis = new ArrayList<>();

    int count = 0;
    for (List<Sollbuchung> gruppe : gruppen.values())
    {
      monitor.setPercentComplete(100 * count++ / gruppen.size());

      Sollbuchung erste = gruppe.get(0);

      if (gruppe.size() == 1)
      {
        if (erste.getBetrag().signum() != 0)
        {
          ergebnis.add(erste);
        }
        else
        {
          // Leere Sollbuchung entfernen
          erste.delete();
        }
        continue;
      }

      BigDecimal summe = BigDecimal.ZERO;
      List<String> verwendungszwecke = new ArrayList<>();

      // Alle Sollbuchungspositionen der Gruppe übernehmen
      for (Sollbuchung sollbuchung : gruppe)
      {
        for (SollbuchungPosition position : sollbuchung
            .getSollbuchungPositionList())
        {
          summe = summe.add(position.getBetrag());

          if (position.getZweck() != null && !position.getZweck().isEmpty())
          {
            verwendungszwecke.add(position.getZweck() + " "
                + position.getBetrag()
                    .setScale(2, java.math.RoundingMode.HALF_UP)
                    .toPlainString());
          }

          // Position der ersten Sollbuchung zuordnen
          if (!sollbuchung.getID().equals(erste.getID()))
          {
            position.setSollbuchung(erste.getID());
            position.store();
          }
        }
      }

      // Sollbuchungen ohne Betrag verwerfen
      if (summe.signum() == 0)
      {
        for (Sollbuchung sollbuchung : gruppe)
        {
          sollbuchung.delete();
        }
        continue;
      }

      // Erste Sollbuchung als Sammelbuchung verwenden
      erste.setBetrag(summe);
      erste.setZweck1(String.join(", ", verwendungszwecke));
      erste.updateForced();

      // Übrige Sollbuchungen entfernen
      for (int i = 1; i < gruppe.size(); i++)
      {
        gruppe.get(i).delete();
      }

      ergebnis.add(erste);
    }

    return ergebnis;
  }

  private BigDecimal erstelleLastschriften(List<Sollbuchung> sollbuchungen,
      Abrechnungslauf abrl, boolean kompakt, ProgressMonitor monitor)
      throws Exception
  {
    BigDecimal gesamtsumme = BigDecimal.ZERO;

    Map<String, List<Sollbuchung>> gruppen = new LinkedHashMap<>();

    for (Sollbuchung sb : sollbuchungen)
    {
      if (sb.getZahlungsweg() != Zahlungsweg.BASISLASTSCHRIFT)
      {
        continue;
      }

      String key = kompakt ? sb.getZahlungsweg() + "|" + sb.getZahlerId()
          : sb.getID();

      gruppen.computeIfAbsent(key, k -> new ArrayList<>()).add(sb);
    }
    monitor.setStatusText("Erstelle Lastschriften");
    int count = 0;
    for (List<Sollbuchung> gruppe : gruppen.values())
    {
      monitor.setPercentComplete(count++ * 100 / gruppen.size());

      Sollbuchung erste = gruppe.get(0);

      BigDecimal summe = BigDecimal.ZERO;
      List<String> verwendungszwecke = new ArrayList<>();

      for (Sollbuchung sb : gruppe)
      {
        summe = summe.add(sb.getBetrag());

        List<SollbuchungPosition> list = sb.getSollbuchungPositionList();
        for (SollbuchungPosition position : list)
        {
          if (position.getZweck() != null && !position.getZweck().isEmpty())
          {
            String zweck = position.getZweck();

            // Bei gemeinsamem Zahler den Namen des Mitglieds ergänzen
            if (kompakt && !sb.getMitglied().getID()
                .equals(sb.getZahlerId().toString()))
            {
              Mitglied mitglied = sb.getMitglied();

              zweck += " " + mitglied.getName().toUpperCase() + ", "
                  + mitglied.getVorname().toUpperCase();
            }

            if (gruppe.size() > 1 || list.size() > 1)
            {
              zweck += " " + position.getBetrag()
                  .setScale(2, RoundingMode.HALF_UP).toPlainString();
            }
            verwendungszwecke.add(zweck);
          }
        }
      }

      if (summe.signum() == 0)
      {
        continue;
      }

      gesamtsumme = gesamtsumme.add(summe);
      String zweck = de.jost_net.OBanToo.StringLatin.Zeichen
          .convert(String.join(", ", verwendungszwecke).toUpperCase());
      if (zweck.length() > 140)
      {
        zweck = zweck.substring(0, 137) + "...";
      }
      Lastschrift ls = getLastschrift(erste, abrl, summe, zweck, kompakt);

      ls.store();
    }

    return gesamtsumme;
  }

  private void erstelleAusgaben(AbrechnungSEPAParam param,
      ProgressMonitor monitor, Abrechnungslauf abrl) throws Exception
  {
    // SEPA-Datei
    if (param.abbuchungsausgabe == Abrechnungsausgabe.SEPA_DATEI)
    {
      writeSepaFile(param, abrl);

      monitor.log(String.format("SEPA-Datei %s geschrieben.",
          param.sepafileRCUR.getAbsolutePath()));
      param.setText(String.format(", SEPA-Datei %s geschrieben.",
          param.sepafileRCUR.getAbsolutePath()));
    }

    // Hibiscus
    if (param.abbuchungsausgabe == Abrechnungsausgabe.HIBISCUS)
    {
      buchenHibiscus(param, abrl);

      monitor.log("Hibiscus-Lastschrift erzeugt.");
      param.setText(", Hibiscus-Lastschrift erzeugt.");
    }

    // PDF
    if (param.pdffileRCUR != null)
    {
      erstellePdf(param, abrl);
    }
  }

  private List<Sollbuchung> abrechnenMitglieder(AbrechnungSEPAParam param,
      Abrechnungslauf abrl, Konto konto, ProgressMonitor monitor)
      throws Exception
  {
    List<Sollbuchung> sollbuchungen = new ArrayList<>();

    if (param.abbuchungsmodus != Abrechnungsmodi.KEINBEITRAG
        && param.abbuchungsmodus != Abrechnungsmodi.FORDERUNG
        && param.abbuchungsmodus != Abrechnungsmodi.ARBEITSEINSATZ)
    {
      DBIterator<Mitglied> list = getAbrechnenMitgliederIt(param);
      // Sätze im Resultset
      int count = 0;
      while (list.hasNext())
      {
        if (isInterrupted())
        {
          throw new ApplicationException("Abrechnung abgebrochen");
        }
        Mitglied m = list.next();

        Sollbuchung sollbuchung = abrechnungMitgliederSub(param, abrl, konto,
            monitor, m, m.getBeitragsgruppe(), true);

        if (sollbuchung != null)
        {
          sollbuchungen.add(sollbuchung);
        }

        DBIterator<SekundaereBeitragsgruppe> sekundaer = Einstellungen
            .getDBService().createList(SekundaereBeitragsgruppe.class);
        sekundaer.addFilter("mitglied=?", m.getID());
        while (sekundaer.hasNext())
        {
          SekundaereBeitragsgruppe sb = sekundaer.next();

          Sollbuchung sollbuchungSekundaer = abrechnungMitgliederSub(param,
              abrl, konto, monitor, m, sb.getBeitragsgruppe(), false);

          if (sollbuchungSekundaer != null)
          {
            sollbuchungen.add(sollbuchungSekundaer);
          }
        }

        monitor.setPercentComplete(
            (int) ((double) count++ / (double) list.size() * 100d));
        monitor.setStatusText(
            String.format("%s, %s abgerechnet", m.getName(), m.getVorname()));
      }
    }
    return sollbuchungen;
  }

  private Sollbuchung abrechnungMitgliederSub(AbrechnungSEPAParam param,
      Abrechnungslauf abrl, Konto konto, ProgressMonitor monitor, Mitglied m,
      Beitragsgruppe bg, boolean primaer)
      throws RemoteException, ApplicationException
  {
    Mitglied mZahler = m.getZahler();
    BigDecimal betr = getBetrag(m, primaer, bg, param);
    if (betr == null)
    {
      return null;
    }
    checkSEPA(param, mZahler, monitor);

    counter++;

    try
    {
      String vzweck;

      if (primaer)
      {
        vzweck = getVerwendungszweck(param);

        boolean ohneLesefelder = !vzweck.contains(Einstellungen.LESEFELD_PRE);

        Map<String, Object> map = new AllgemeineMap().getMap(null);
        map = new MitgliedMap().getMap(m, map, ohneLesefelder);
        map = new AbrechnungsParameterMap().getMap(param, map);

        vzweck = VelocityTool.eval(map, vzweck, true);
      }
      else
      {
        vzweck = bg.getBezeichnung();
      }

      SollbuchungPosition sp = Einstellungen.getDBService()
          .createObject(SollbuchungPosition.class, null);

      sp.setBetrag(betr);
      sp.setBuchungsartId(bg.getBuchungsartId());
      sp.setBuchungsklasseId(bg.getBuchungsklasseId());
      sp.setDatum(param.faelligkeit);
      sp.setZweck(vzweck);

      if ((Boolean) Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
      {
        sp.setSteuer(bg.getSteuer());
      }

      return erstelleSollbuchung(m, mZahler, mZahler.getZahlungsweg(),
          List.of(sp), param, abrl);

    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Abrechnungslauf bei: "
          + Adressaufbereitung.getNameVorname(m), e);
      throw new ApplicationException(
          Adressaufbereitung.getNameVorname(m) + ": " + e.getMessage());
    }
  }

  private List<Sollbuchung> abbuchenZusatzbetraege(AbrechnungSEPAParam param,
      Abrechnungslauf abrl, ProgressMonitor monitor) throws Exception
  {
    List<Sollbuchung> sollbuchungen = new ArrayList<>();

    int count = 0;
    List<Zusatzbetrag> zusatzbetraege = param.zusatzbetraegeList;
    if (zusatzbetraege == null)
    {
      zusatzbetraege = getAbrechnenZusatzbetragList(param);
    }
    for (Zusatzbetrag z : zusatzbetraege)
    {
      if (isInterrupted())
      {
        throw new ApplicationException("Abrechnung abgebrochen");
      }
      if (param.stichtag == null || z.isAktiv(param.stichtag))
      {
        Mitglied m = z.getMitglied();
        Mitglied mZahler = z.getMitgliedzahltSelbst() ? m : m.getZahler();

        Integer zahlungsweg;
        if (z.getZahlungsweg() != null
            && z.getZahlungsweg().getKey() != Zahlungsweg.STANDARD)
        {
          zahlungsweg = z.getZahlungsweg().getKey();
        }
        else
        {
          zahlungsweg = mZahler.getZahlungsweg();
        }

        if (zahlungsweg == Zahlungsweg.BASISLASTSCHRIFT)
        {
          checkSEPA(param, mZahler, monitor);
        }

        counter++;
        String vzweck = z.getBuchungstext();
        try
        {
          boolean ohneLesefelder = !vzweck.contains(Einstellungen.LESEFELD_PRE);
          Map<String, Object> map = new AllgemeineMap().getMap(null);
          map = new MitgliedMap().getMap(m, map, ohneLesefelder);
          map = new AbrechnungsParameterMap().getMap(param, map);
          map = new ZusatzbetragMap().getMap(z, map);

          vzweck = VelocityTool.eval(map, vzweck, true);

          SollbuchungPosition sp = Einstellungen.getDBService()
              .createObject(SollbuchungPosition.class, null);

          sp.setBetrag(z.getBetrag());
          sp.setDatum(z.getFaelligkeit());
          sp.setZweck(vzweck);

          if (z.getBuchungsart() != null)
          {
            sp.setBuchungsartId(z.getBuchungsartId());
          }
          if (z.getBuchungsklasseId() != null)
          {
            sp.setBuchungsklasseId(z.getBuchungsklasseId());
          }

          if ((Boolean) Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
          {
            sp.setSteuer(z.getSteuer());
          }

          Sollbuchung sollbuchung = erstelleSollbuchung(m, mZahler, zahlungsweg,
              List.of(sp), param, abrl);

          sollbuchungen.add(sollbuchung);
        }
        catch (Exception e)
        {
          Logger.error("Fehler beim Abrechnen des Zusatzbetrags von: "
              + Adressaufbereitung.getNameVorname(m), e);
          throw new ApplicationException(
              Adressaufbereitung.getNameVorname(m) + ": " + e.getMessage());
        }

        Date faelligkeit = z.getFaelligkeit();
        if (z.getIntervall().intValue() != IntervallZusatzzahlung.KEIN
            && (z.getEndedatum() == null
                || z.getFaelligkeit().getTime() <= z.getEndedatum().getTime()))
        {
          z.setFaelligkeit(Datum.addInterval(faelligkeit, z.getIntervall(),
              z.getStartdatum()));
        }
        try
        {
          if (abrl != null && !z.isNewObject())
          {
            ZusatzbetragAbrechnungslauf za = (ZusatzbetragAbrechnungslauf) Einstellungen
                .getDBService()
                .createObject(ZusatzbetragAbrechnungslauf.class, null);
            za.setAbrechnungslauf(abrl);
            za.setZusatzbetrag(z);
            za.setLetzteAusfuehrung(z.getAusfuehrung());
            za.store();
            z.setAusfuehrung(faelligkeit);
            z.store();
          }
        }
        catch (ApplicationException e)
        {
          String debString = z.getStartdatum() + ", " + z.getEndedatum() + ", "
              + z.getIntervallText() + ", " + z.getBuchungstext() + ", "
              + z.getBetrag();
          Logger.error(Adressaufbereitung.getNameVorname(z.getMitglied()) + " "
              + debString, e);
          monitor.log(z.getMitglied().getName() + " " + debString + " " + e);
          throw e;
        }
        monitor
            .setStatusText(String.format("Zusatzbetrag von %s, %s abgerechnet",
                m.getName(), m.getVorname()));
      }
      monitor.setPercentComplete(
          (int) ((double) count++ / (double) zusatzbetraege.size() * 100d));
    }

    return sollbuchungen;
  }

  private void writeSepaFile(AbrechnungSEPAParam param, Abrechnungslauf abrl)
      throws Exception
  {
    Properties ls_properties = new Properties();
    ls_properties.setProperty("src.bic", StringTool
        .trimToEmpty((String) Einstellungen.getEinstellung(Property.BIC)));
    ls_properties.setProperty("src.iban", StringTool
        .trimToEmpty((String) Einstellungen.getEinstellung(Property.IBAN)));
    ls_properties.setProperty("src.name", StringTool
        .trimToEmpty((String) Einstellungen.getEinstellung(Property.NAME)));
    String epochtime = Long.toString(System.currentTimeMillis());
    DateFormat isoDate = new SimpleDateFormat(SepaUtil.DATE_FORMAT);
    ls_properties.setProperty("sepaid", epochtime);
    ls_properties.setProperty("pmtinfid", epochtime);
    ls_properties.setProperty("sequencetype", "RCUR");
    ls_properties.setProperty("targetdate",
        param.faelligkeit != null ? isoDate.format(param.faelligkeit)
            : SepaUtil.DATE_UNDEFINED);
    ls_properties.setProperty("type", "CORE");
    ls_properties.setProperty("batchbook", "");

    String creditorid = StringTool.trimToEmpty(
        (String) Einstellungen.getEinstellung(Property.GLAEUBIGERID));

    int counter = 0;

    for (Lastschrift ls : abrl.getLastschriften())
    {
      ls_properties.setProperty(SepaUtil.insertIndex("dst.bic", counter),
          StringTool.trimToEmpty(ls.getBic()));
      ls_properties.setProperty(SepaUtil.insertIndex("dst.iban", counter),
          StringTool.trimToEmpty(ls.getIban()));

      String name = StringTool.trimToEmpty(ls.getVorname()) + " "
          + StringTool.trimToEmpty(ls.getName());

      ls_properties.setProperty(SepaUtil.insertIndex("dst.name", counter),
          name.trim());
      ls_properties.setProperty(SepaUtil.insertIndex("btg.value", counter),
          ls.getBetrag().toString());
      ls_properties.setProperty(SepaUtil.insertIndex("btg.curr", counter),
          HBCIProperties.CURRENCY_DEFAULT_DE);
      ls_properties.setProperty(SepaUtil.insertIndex("usage", counter),
          StringTool.trimToEmpty(ls.getVerwendungszweck()));
      ls_properties.setProperty(SepaUtil.insertIndex("endtoendid", counter),
          "NOTPROVIDED");
      ls_properties.setProperty(SepaUtil.insertIndex("creditorid", counter),
          creditorid);
      ls_properties.setProperty(SepaUtil.insertIndex("mandateid", counter),
          StringTool.trimToEmpty(ls.getMandatID()));
      ls_properties.setProperty(SepaUtil.insertIndex("manddateofsig", counter),
          isoDate.format(ls.getMandatDatum()));
      ls_properties.setProperty(SepaUtil.insertIndex("purposecode", counter),
          "OTHR");

      counter++;
    }

    try (OutputStream os = Files.newOutputStream(param.sepafileRCUR.toPath()))
    {
      System.setProperty("sepa.pain.formatted", "true");

      @SuppressWarnings("unchecked")
      ISEPAGenerator<Properties> sepagenerator = SEPAGeneratorFactory
          .get("LastSEPA", param.sepaVersion);
      sepagenerator.generate(ls_properties, os, true);
    }
  }

  private void buchenHibiscus(AbrechnungSEPAParam param, Abrechnungslauf abrl)
      throws ApplicationException
  {
    try
    {
      // Alle Zahler werden als Folgelastschrift zur selben Fälligkeit
      // eingezogen, es entsteht deshalb genau eine Sammellastschrift
      SepaSammelLastschrift sammler = (SepaSammelLastschrift) param.service
          .createObject(SepaSammelLastschrift.class, null);
      sammler.setKonto(param.konto);
      sammler.setSequenceType(SepaLastSequenceType.RCUR);
      sammler.setType(SepaLastType.CORE);
      sammler.setTargetDate(param.faelligkeit);
      sammler.setBezeichnung(getVerwendungszweck(param) + " "
          + SepaLastSequenceType.RCUR.getDescription() + " vom "
          + new JVDateFormatDATETIME().format(new Date()));

      sammler.transactionBegin();
      try
      {
        sammler.store();
        for (Lastschrift ls : abrl.getLastschriften())
        {
          SepaSammelLastBuchung sl = sammler.createBuchung();
          sl.setBetrag(ls.getBetrag().doubleValue());
          sl.setCreditorId(
              (String) Einstellungen.getEinstellung(Property.GLAEUBIGERID));
          String name = StringTool.trimToEmpty(ls.getVorname()) + " "
              + StringTool.trimToEmpty(ls.getName());
          sl.setGegenkontoName(name.trim());
          sl.setGegenkontoBLZ(ls.getBic());
          sl.setGegenkontoNummer(ls.getIban());
          sl.setMandateId(ls.getMandatID());
          sl.setSignatureDate(ls.getMandatDatum());
          sl.setZweck(ls.getVerwendungszweck());
          sl.store();
        }
        sammler.transactionCommit();
      }
      catch (Exception e)
      {
        try
        {
          sammler.transactionRollback();
        }
        catch (RemoteException e2)
        {
          Logger.error("Fehler beim Rollback der Hibiscus Lastschrift", e2);
        }
        throw e;
      }
      // Hibiscus hat den Auftrag jetzt gespeichert
      hibiscusAuftrag = sammler;
      // Damit Hibiscus seine Listen aktualisiert
      Application.getMessagingFactory().sendMessage(new ImportMessage(sammler));

      abrl.setHibiscusAuftragId(Long.valueOf(sammler.getID()));
      abrl.store();
    }
    catch (RemoteException e)
    {
      throw new ApplicationException(e);
    }
  }

  private String getVerwendungszweck(AbrechnungSEPAParam param)
      throws RemoteException, ApplicationException
  {
    Map<String, Object> map = new AllgemeineMap().getMap(null);
    map = new AbrechnungsParameterMap().getMap(param, map);
    return VelocityTool.eval(map, param.verwendungszweck);
  }

  private String getVerwendungszweckName(ILastschrift adr,
      String verwendungszweck) throws RemoteException
  {
    String id = adr.getID();
    if (adr instanceof Mitglied
        && (Boolean) Einstellungen
            .getEinstellung(Property.EXTERNEMITGLIEDSNUMMER)
        && ((Mitglied) adr).getMitgliedstyp().getID()
            .equals(Mitgliedstyp.MITGLIED))
    {
      id = ((Mitglied) adr).getExterneMitgliedsnummer();
    }
    String mitgliedname = id + "/"
        + Adressaufbereitung.getNameVorname(adr).toUpperCase();

    verwendungszweck = mitgliedname + " " + verwendungszweck;
    if (verwendungszweck.length() >= 140)
    {
      verwendungszweck = verwendungszweck.substring(0, 136) + "...";
    }
    return verwendungszweck;
  }

  private Abrechnungslauf getAbrechnungslauf(AbrechnungSEPAParam param)
      throws RemoteException, ApplicationException
  {
    Abrechnungslauf abrl = (Abrechnungslauf) Einstellungen.getDBService()
        .createObject(Abrechnungslauf.class, null);
    abrl.setDatum(new Date());
    abrl.setAbbuchungsausgabe(param.abbuchungsausgabe.getKey());
    abrl.setFaelligkeit(param.faelligkeit);
    abrl.setDtausdruck(param.sepaprint);
    abrl.setEingabedatum(param.vondatum);
    abrl.setAustrittsdatum(param.bisdatum);
    abrl.setModus(param.abbuchungsmodus);
    abrl.setStichtag(param.stichtag);
    abrl.setZahlungsgrund(getVerwendungszweck(param));
    abrl.setZusatzbetraege(param.zusatzbetraege);
    abrl.setAbgeschlossen(false);
    abrl.setBemerkung("");
    abrl.store();
    return abrl;
  }

  private Lastschrift getLastschrift(Sollbuchung sollbuchung,
      Abrechnungslauf abrl, BigDecimal betrag, String zweck, boolean kompakt)
      throws RemoteException
  {
    Lastschrift ls = (Lastschrift) Einstellungen.getDBService()
        .createObject(Lastschrift.class, null);
    ls.setAbrechnungslauf(Integer.parseInt(abrl.getID()));
    ls.setMitglied(sollbuchung.getZahlerId().intValue());

    Mitglied m = sollbuchung.getZahler();

    ls.setPersonenart(m.getPersonenart());
    ls.setAnrede(m.getAnrede());
    ls.setTitel(m.getTitel());
    ls.setName(m.getName());
    ls.setVorname(m.getVorname());
    ls.setStrasse(m.getStrasse());
    ls.setAdressierungszusatz(m.getAdressierungszusatz());
    ls.setPlz(m.getPlz());
    ls.setOrt(m.getOrt());
    ls.setStaat(m.getStaatCode());
    ls.setEmail(m.getEmail());
    ls.setGeschlecht(m.getGeschlecht());

    // Bei nicht kompakter Abbuchung Daten des Mitglieds und nicht die des
    // Zahlers verwenden.
    boolean zahlernameinlastschrift = (Boolean) Einstellungen
        .getEinstellung(Property.ZAHLERBEILASTSCHRIFT);

    Mitglied mZweck = m;
    if (!kompakt)
    {
      mZweck = sollbuchung.getMitglied();
    }
    if (zahlernameinlastschrift)
    {
      zweck = getVerwendungszweckName(mZweck, zweck);
    }
    else if (!kompakt && !m.getID().equals(mZweck.getID()))
    {
      zweck += " " + mZweck.getName().toUpperCase() + ", "
          + mZweck.getVorname().toUpperCase();
    }

    ls.setVerwendungszweck(zweck);
    ls.setBetrag(betrag);
    ls.setBic(m.getBic());
    ls.setIban(m.getIban());
    ls.setMandatDatum(m.getMandatDatum());
    ls.setMandatSequence("RCUR");
    ls.setMandatID(m.getMandatID());

    return ls;
  }

  private void erstelleRechnungen(List<Sollbuchung> sollbuchungen,
      AbrechnungSEPAParam param, ProgressMonitor monitor) throws Exception
  {
    if (param.rechnungsformular == null)
    {
      throw new ApplicationException("Kein Rechnungs-Formular ausgewählt");
    }

    monitor.setStatusText("Erstelle Rechnungen");
    int count = 0;
    for (Sollbuchung sollb : sollbuchungen)
    {
      monitor.setPercentComplete(count++ * 100 / sollbuchungen.size());

      Rechnung re = (Rechnung) Einstellungen.getDBService()
          .createObject(Rechnung.class, null);

      re.setFormular(param.rechnungsformular);
      re.setDatum(param.rechnungsdatum);
      re.fill(sollb);
      re.store();

      sollb.setRechnung(re);

      String zweck = sollb.getZweck1();

      if (param.rechnungstext != null && !param.rechnungstext.trim().isEmpty())
      {
        boolean ohneLesefelder = !param.rechnungstext
            .contains(Einstellungen.LESEFELD_PRE);

        Map<String, Object> map = new AllgemeineMap().getMap(null);
        map = new MitgliedMap().getMap(sollb.getMitglied(), map,
            ohneLesefelder);
        map = new RechnungMap().getMap(re, map);
        map = new AbrechnungsParameterMap().getMap(param, map);

        zweck = VelocityTool.eval(map, param.rechnungstext, true);
      }

      sollb.setZweck1(zweck);
      sollb.updateForced();

      re.setRechnungstext(zweck);
      re.store();
    }
  }

  private void erstelleIstbuchungen(List<Sollbuchung> sollbuchungen,
      Abrechnungslauf abrl, Konto konto, AbrechnungSEPAParam param,
      ProgressMonitor monitor) throws Exception
  {
    if ((Boolean) Einstellungen
        .getEinstellung(Property.KEINEISTBUCHUNGBEILASTSCHRIFT))
    {
      return;
    }

    monitor.setStatusText("Erstelle Istbuchungen");
    int count = 0;
    for (Sollbuchung sollb : sollbuchungen)
    {
      monitor.setPercentComplete(count++ * 100 / sollbuchungen.size());

      if (sollb.getZahlungsweg() != Zahlungsweg.BASISLASTSCHRIFT)
      {
        continue;
      }

      Mitglied mitglied = sollb.getMitglied();

      Buchung buchung = (Buchung) Einstellungen.getDBService()
          .createObject(Buchung.class, null);

      buchung.setAbrechnungslauf(abrl);
      buchung.setBetrag(sollb.getBetrag());
      buchung.setDatum(sollb.getDatum());
      buchung.setKonto(konto);
      buchung.setName(Adressaufbereitung.getNameVorname(mitglied));
      buchung.setZweck(sollb.getZweck1());
      buchung.setIban("");
      buchung.setVerzicht(false);
      buchung.setArt("Lastschrift");
      buchung.setKommentar("Abrechnungslauf " + abrl.getNr() + " vom "
          + Datum.formatDate(abrl.getDatum()));
      buchung.setBezeichnungSachzuwendung("");
      buchung.setHerkunftSpende(HerkunftSpende.KEINEANGABEN);
      buchung.setUnterlagenWertermittlung(false);
      buchung.setGeprueft(false);
      buchung.store();

      Rechnung re = sollb.getRechnung();

      if (re != null && param.rechnungsdokumentSpeichern)
      {
        storeBuchungsDokument(re, buchung, sollb.getDatum());
      }

      SplitbuchungUtil.autoSplit(buchung, sollb, true);
    }
  }

  private void checkSEPA(AbrechnungSEPAParam param, Mitglied m,
      ProgressMonitor monitor) throws RemoteException, ApplicationException
  {
    // Wenn nicht Basislastschrift, dann kein Check nötig
    if (m.getZahlungsweg() == null
        || m.getZahlungsweg() != Zahlungsweg.BASISLASTSCHRIFT)
    {
      return;
    }
    // Check SEPA wenn nicht deaktiviert
    if (!param.sepacheckdisable)
    {
      try
      {
        m.checkSEPA();
      }
      catch (ApplicationException ae)
      {
        String errortext = ae.getLocalizedMessage();
        monitor.log(errortext);
        throw new ApplicationException(errortext);
      }
    }
  }

  public static DBIterator<Mitglied> getAbrechnenMitgliederIt(
      AbrechnungSEPAParam param) throws RemoteException
  {
    // Alle Mitglieder lesen
    DBIterator<Mitglied> list = Einstellungen.getDBService()
        .createList(Mitglied.class);
    MitgliedUtils.setMitglied(list);

    // Das Mitglied muss bereits eingetreten sein
    Date stichtag = param.stichtag;
    list.addFilter("(eintritt <= ? or eintritt is null) ",
        new java.sql.Date(stichtag.getTime()));
    // Das Mitglied darf noch nicht ausgetreten sein
    list.addFilter("(austritt is null or austritt > ?)",
        new java.sql.Date(stichtag.getTime()));
    // Bei Abbuchungen im Laufe des Jahres werden nur die Mitglieder
    // berücksichtigt, die bis zu einem bestimmten Zeitpunkt ausgetreten sind.
    if (param.bisdatum != null)
    {
      list.addFilter("(austritt <= ?)",
          new java.sql.Date(param.bisdatum.getTime()));
    }
    // Bei Abbuchungen im Laufe des Jahres werden nur die Mitglieder
    // berücksichtigt, die ab einem bestimmten Zeitpunkt eingetreten sind.
    if (param.vondatum != null)
    {
      list.addFilter("eintritt >= ?",
          new java.sql.Date(param.vondatum.getTime()));
    }
    if (param.voneingabedatum != null)
    {
      list.addFilter("eingabedatum >= ?",
          new java.sql.Date(param.voneingabedatum.getTime()));
    }
    if ((Integer) Einstellungen.getEinstellung(
        Property.BEITRAGSMODEL) == Beitragsmodel.MONATLICH12631.getKey())
    {
      if (param.abbuchungsmodus == Abrechnungsmodi.HAVIMO)
      {
        list.addFilter(
            "(zahlungsrhytmus = ? or zahlungsrhytmus = ? or zahlungsrhytmus = ?)",
            Integer.valueOf(Zahlungsrhythmus.HALBJAEHRLICH),
            Integer.valueOf(Zahlungsrhythmus.VIERTELJAEHRLICH),
            Integer.valueOf(Zahlungsrhythmus.MONATLICH));
      }
      if (param.abbuchungsmodus == Abrechnungsmodi.JAVIMO)
      {
        list.addFilter(
            "(zahlungsrhytmus = ? or zahlungsrhytmus = ? or zahlungsrhytmus = ?)",
            Integer.valueOf(Zahlungsrhythmus.JAEHRLICH),
            Integer.valueOf(Zahlungsrhythmus.VIERTELJAEHRLICH),
            Integer.valueOf(Zahlungsrhythmus.MONATLICH));
      }
      if (param.abbuchungsmodus == Abrechnungsmodi.VIMO)
      {
        list.addFilter("(zahlungsrhytmus = ? or zahlungsrhytmus = ?)",
            Integer.valueOf(Zahlungsrhythmus.VIERTELJAEHRLICH),
            Integer.valueOf(Zahlungsrhythmus.MONATLICH));
      }
      if (param.abbuchungsmodus == Abrechnungsmodi.MO)
      {
        list.addFilter("zahlungsrhytmus = ?",
            Integer.valueOf(Zahlungsrhythmus.MONATLICH));
      }
      if (param.abbuchungsmodus == Abrechnungsmodi.VI)
      {
        list.addFilter("zahlungsrhytmus = ?",
            Integer.valueOf(Zahlungsrhythmus.VIERTELJAEHRLICH));
      }
      if (param.abbuchungsmodus == Abrechnungsmodi.HA)
      {
        list.addFilter("zahlungsrhytmus = ?",
            Integer.valueOf(Zahlungsrhythmus.HALBJAEHRLICH));
      }
      if (param.abbuchungsmodus == Abrechnungsmodi.JA)
      {
        list.addFilter("zahlungsrhytmus = ?",
            Integer.valueOf(Zahlungsrhythmus.JAEHRLICH));
      }
    }

    list.setOrder("ORDER BY zahlungsweg, name, vorname");
    return list;
  }

  @SuppressWarnings("unchecked")
  public static List<Zusatzbetrag> getAbrechnenZusatzbetragList(
      AbrechnungSEPAParam param) throws RemoteException
  {
    DBIterator<Zusatzbetrag> list = Einstellungen.getDBService()
        .createList(Zusatzbetrag.class);
    // etwas vorfiltern um die Ergebnise zu reduzieren
    list.addFilter("(intervall != 0 or ausfuehrung is null)");
    if (param.stichtag != null)
    {
      list.addFilter("(endedatum is null or endedatum >= ?)", param.stichtag);
    }
    return PseudoIterator.asList(list);
  }

  public static BigDecimal getBetrag(Mitglied m, boolean primaer,
      Beitragsgruppe bg, AbrechnungSEPAParam param)
      throws RemoteException, ApplicationException
  {
    BigDecimal betr;
    if (((Integer) Einstellungen.getEinstellung(
        Property.BEITRAGSMODEL) == Beitragsmodel.FLEXIBEL.getKey())
        && (m.getZahlungstermin() != null
            && !m.getZahlungstermin().isAbzurechnen(param.abrechnungsmonat)))
    {
      return null;
    }

    try
    {
      betr = BeitragsUtil.getBeitrag(
          Beitragsmodel.getByKey(
              (Integer) Einstellungen.getEinstellung(Property.BEITRAGSMODEL)),
          m.getZahlungstermin(), m.getZahlungsrhythmus(), bg, param.stichtag,
          m);
    }
    catch (NullPointerException e)
    {
      throw new ApplicationException(
          "Zahlungsinformationen bei " + Adressaufbereitung.getNameVorname(m));
    }
    if (primaer && ((Boolean) Einstellungen
        .getEinstellung(Property.INDIVIDUELLEBEITRAEGE)
        && m.getIndividuellerBeitrag() != null))
    {
      betr = m.getIndividuellerBeitrag();
    }
    if (betr.signum() == 0)
    {
      return null;
    }
    return betr;
  }

  private void erstellePdf(AbrechnungSEPAParam param, Abrechnungslauf abrl)
      throws Exception
  {
    try (FileOutputStream os = new FileOutputStream(param.pdffileRCUR);
        Reporter reporter = new Reporter(os, "SEPA-Basislastschriften", null))
    {
      // Gläubigerinformationen
      reporter.addLight("Gläubiger: " + StringTool
          .trimToEmpty((String) Einstellungen.getEinstellung(Property.NAME)),
          9);

      reporter.addLight("IBAN: " + StringTool
          .trimToEmpty((String) Einstellungen.getEinstellung(Property.IBAN)),
          9);

      reporter.addLight(
          "BIC: " + StringTool
              .trimToEmpty((String) Einstellungen.getEinstellung(Property.BIC)),
          9);

      reporter
          .addLight(
              "Gläubiger-ID: " + StringTool.trimToEmpty(
                  (String) Einstellungen.getEinstellung(Property.GLAEUBIGERID)),
              9);

      reporter.addLight("Fälligkeit: "
          + (param.faelligkeit != null ? Datum.formatDate(param.faelligkeit)
              : ""),
          9);

      // Tabellenkopf
      BaseColor headerColor = BaseColor.LIGHT_GRAY;

      reporter.addHeaderColumn("Name", Element.ALIGN_LEFT, 3, headerColor);
      reporter.addHeaderColumn("IBAN", Element.ALIGN_LEFT, 4, headerColor);
      reporter.addHeaderColumn("Mandat-ID", Element.ALIGN_LEFT, 3, headerColor);
      reporter.addHeaderColumn("Mandatdatum", Element.ALIGN_LEFT, 2,
          headerColor);
      reporter.addHeaderColumn("Betrag", Element.ALIGN_RIGHT, 3, headerColor);
      reporter.addHeaderColumn("Verwendungszweck", Element.ALIGN_LEFT, 3,
          headerColor);

      reporter.createHeader();

      BigDecimal gesamtbetrag = BigDecimal.ZERO;

      NumberFormat currencyFormat = NumberFormat
          .getCurrencyInstance(Locale.GERMANY);

      DateFormat dateFormat = new SimpleDateFormat("dd.MM.yyyy");

      // Lastschriften
      for (Lastschrift ls : abrl.getLastschriften())
      {
        String name = StringTool.trimToEmpty(ls.getVorname()) + " "
            + StringTool.trimToEmpty(ls.getName());

        reporter.addColumn(name.trim(), Element.ALIGN_LEFT);
        reporter.addColumn(ls.getIban(), Element.ALIGN_LEFT);
        reporter.addColumn(ls.getMandatID(), Element.ALIGN_LEFT);

        reporter.addColumn(
            ls.getMandatDatum() != null ? dateFormat.format(ls.getMandatDatum())
                : "",
            Element.ALIGN_LEFT);

        reporter.addColumn(
            ls.getBetrag() != null ? currencyFormat.format(ls.getBetrag()) : "",
            Element.ALIGN_RIGHT);

        reporter.addColumn(ls.getVerwendungszweck(), Element.ALIGN_LEFT);

        if (ls.getBetrag() != null)
        {
          gesamtbetrag = gesamtbetrag.add(ls.getBetrag());
        }
      }

      reporter.closeTable();

      // Zusammenfassung
      reporter.add(new Paragraph(" "));

      Paragraph summe = new Paragraph(
          "Anzahl Lastschriften: " + abrl.getLastschriften().size()
              + "    Gesamtbetrag: " + currencyFormat.format(gesamtbetrag),
          Reporter.getFreeSansBold(9));

      summe.setAlignment(Element.ALIGN_RIGHT);

      reporter.add(summe);
    }

    pdfDatei = new File(param.pdffileRCUR);
  }

  private void erstelleGegenbuchung(Abrechnungslauf abrl, Konto konto,
      AbrechnungSEPAParam param, BigDecimal summe) throws Exception
  {
    if ((Boolean) Einstellungen
        .getEinstellung(Property.KEINEISTBUCHUNGBEILASTSCHRIFT))
    {
      return;
    }

    Buchung buchung = (Buchung) Einstellungen.getDBService()
        .createObject(Buchung.class, null);

    buchung.setAbrechnungslauf(abrl);
    buchung.setBetrag(summe);
    buchung.setDatum(param.faelligkeit);
    buchung.setKonto(konto);
    buchung.setName("JVerein");
    buchung.setZweck("Gegenbuchung");
    buchung.setIban("");
    buchung.setVerzicht(false);
    buchung.setArt("Lastschrift");
    buchung.setKommentar("Abrechnungslauf " + abrl.getNr() + " vom "
        + Datum.formatDate(abrl.getDatum()));
    buchung.setBezeichnungSachzuwendung("");
    buchung.setHerkunftSpende(HerkunftSpende.KEINEANGABEN);
    buchung.setUnterlagenWertermittlung(false);
    buchung.setGeprueft(false);
    buchung.store();
  }

  private Sollbuchung erstelleSollbuchung(Mitglied mitglied, Mitglied zahler,
      int zahlungsweg, List<SollbuchungPosition> positionen,
      AbrechnungSEPAParam param, Abrechnungslauf abrl)
      throws RemoteException, ApplicationException
  {
    Sollbuchung sollb = (Sollbuchung) Einstellungen.getDBService()
        .createObject(Sollbuchung.class, null);

    sollb.setAbrechnungslauf(abrl);
    sollb.setZahlungsweg(zahlungsweg);
    sollb.setZahlerId(Long.parseLong(zahler.getID()));
    sollb.setDatum(param.faelligkeit);
    sollb.setMitglied(mitglied);

    sollb.setZweck1(" ");
    sollb.setBetrag(BigDecimal.ZERO);
    sollb.store();

    BigDecimal summe = BigDecimal.ZERO;

    for (SollbuchungPosition sp : positionen)
    {
      summe = summe.add(sp.getBetrag());
      sp.setSollbuchung(sollb.getID());
      sp.store();
    }

    sollb.setBetrag(summe);

    String zweck = positionen.get(0).getZweck();
    sollb.setZweck1(zweck);

    sollb.updateForced();

    return sollb;
  }
}
