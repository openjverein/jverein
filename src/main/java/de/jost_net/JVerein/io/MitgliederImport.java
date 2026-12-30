package de.jost_net.JVerein.io;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.rmi.RemoteException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import jakarta.mail.internet.AddressException;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.io.Adressbuch.Adressaufbereitung;
import de.jost_net.JVerein.keys.ArtBeitragsart;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.keys.Datentyp;
import de.jost_net.JVerein.keys.SepaMandatIdSource;
import de.jost_net.JVerein.keys.Staat;
import de.jost_net.JVerein.keys.Zahlungsrhythmus;
import de.jost_net.JVerein.keys.Zahlungstermin;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Beitragsgruppe;
import de.jost_net.JVerein.rmi.SekundaereBeitragsgruppe;
import de.jost_net.JVerein.rmi.Felddefinition;
import de.jost_net.JVerein.rmi.Eigenschaft;
import de.jost_net.JVerein.rmi.Eigenschaften;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Zusatzfelder;
import de.jost_net.JVerein.server.EigenschaftenNode;
import de.jost_net.JVerein.util.Datum;
import de.jost_net.JVerein.util.EmailValidator;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.OBanToo.SEPA.IBAN;
import de.jost_net.OBanToo.SEPA.SEPAException;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.ObjectNotFoundException;
import de.willuhn.jameica.gui.dialogs.YesNoDialog;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class MitgliederImport implements Importer
{
  /**
   * Feste Spalten, die der Import neben den Spalten aus {@link Pflichtfeld}
   * auswertet. Fehlt eine Spalte hier, wird sie als unbekannt gemeldet.
   */
  private static final Set<String> WEITERE_SPALTEN = Set.of(
      "abweichende_zahlerid", "adressierungszusatz", "adresstyp", "anrede",
      "austritt", "bic", "email", "geschlecht", "handy", "id",
      "individuellerbeitrag", "kontoinhaber", "kuendigung", "mandatversion",
      "ort", "personenart", "plz", "staat", "sterbetag", "strasse",
      "telefondienstlich", "telefonprivat", "titel", "vermerk1", "vermerk2",
      "voll_zahlerid", "zahlungsrhythmus", "zahlungstermin", "zahlungsweg");

  @Override
  public void doImport(Object context, IOFormat format, File file,
      String encoding, ProgressMonitor monitor) throws Exception
  {
    ResultSet results;
    try
    {
      Properties props = new java.util.Properties();
      props.put("separator", ";");
      props.put("suppressHeaders", "false");
      props.put("charset", encoding);
      String path = file.getParent();
      String fil = file.getName();
      int pos = fil.lastIndexOf('.');
      props.put("fileExtension", fil.substring(pos));

      Class.forName("org.relique.jdbc.csv.CsvDriver");
      Connection conn = DriverManager.getConnection("jdbc:relique:csv:" + path,
          props);
      Statement stmt = conn.createStatement(ResultSet.TYPE_SCROLL_SENSITIVE,
          ResultSet.CONCUR_READ_ONLY);
      results = stmt
          .executeQuery("SELECT * FROM \"" + fil.substring(0, pos) + "\"");

      try
      {
        results.findColumn("id");
        boolean showDialog = false;
        String id = null;
        Integer intId = null;
        while (results.next())
        {
          id = results.getString("id");
          if (id != null && !id.isBlank())
          {
            try
            {
              intId = Integer.parseInt(id);
              if (intId > 0)
              {
                showDialog = true;
                break;
              }
            }
            catch (NumberFormatException ex)
            {
              throw new ApplicationException("Zeile " + (results.getRow() + 1)
                  + ": Mitglied ID " + id + " ist keine gültige Integer Zahl.");
            }
          }
        }

        if (showDialog)
        {
          YesNoDialog dialog = new YesNoDialog(YesNoDialog.POSITION_CENTER);
          dialog.setTitle("Mitglieder überschreiben");
          dialog.setText("In der Importdatei ist die Spalte \"id\" vorhanden,\n"
              + "es werden die Felder der existierenden Mitglieder mit dieser ID\n"
              + "geändert und ggf. geleert.\n" + "Soll fortgefahren werden?");
          if (!(boolean) dialog.open())
          {
            throw new ApplicationException("Import abgebrochen");
          }
        }
      }
      catch (SQLException e)
      {
        // id nicht vorhanden
      }
      results.beforeFirst();

      /* Zusatzfelder ermitteln und in Liste ablegen */
      DBIterator<Felddefinition> felddefinitionIt = Einstellungen.getDBService()
          .createList(Felddefinition.class);
      LinkedList<Felddefinition> zusfeldList = new LinkedList<>();
      for (int i = 0; i < felddefinitionIt.size(); i++)
      {
        try
        {
          Felddefinition f = (Felddefinition) felddefinitionIt.next();
          results.findColumn("zusatzfeld_" + f.getName());
          zusfeldList.add(f);
        }
        catch (SQLException e)
        {
          // Feld nicht vorhanden
        }
      }

      /* Eigenschaften ermitteln und in Liste ablegen */
      DBIterator<Eigenschaft> eigenschaftenIt = Einstellungen.getDBService()
          .createList(Eigenschaft.class);
      LinkedList<Eigenschaft> eigenschaftList = new LinkedList<>();
      for (int i = 0; i < eigenschaftenIt.size(); i++)
      {
        try
        {
          Eigenschaft e = (Eigenschaft) eigenschaftenIt.next();
          results.findColumn("eigenschaft_" + e.getBezeichnung());
          eigenschaftList.add(e);
        }
        catch (SQLException e)
        {
          // Eigenschaft nicht vorhanden
        }
      }

      /* Sekundaere Beitragsgruppen ermitteln und in Liste ablegen */
      DBIterator<Beitragsgruppe> beitragsgruppenIt = Einstellungen
          .getDBService().createList(Beitragsgruppe.class);
      LinkedList<Beitragsgruppe> sekundaerList = new LinkedList<>();
      for (int i = 0; i < beitragsgruppenIt.size(); i++)
      {
        try
        {
          Beitragsgruppe bg = (Beitragsgruppe) beitragsgruppenIt.next();
          results.findColumn("sekundaer_" + bg.getBezeichnung());
          sekundaerList.add(bg);
        }
        catch (SQLException e)
        {
          // Sekundaere Beitragsgruppe nicht vorhanden
        }
      }

      meldeUnbekannteSpalten(results.getMetaData(), zusfeldList,
          eigenschaftList, sekundaerList, monitor);

      DBTransaction.starten();
      int anz = 0;
      int zeilen = results.getFetchSize();
      // Zeilen mit voll_zahlerid werden erst im zweiten Durchlauf
      // verarbeitet, damit der Vollzahler unabhängig von der Reihenfolge in der
      // Datei bereits gespeichert ist.
      ZeilenDurchlauf durchlauf = new ZeilenDurchlauf(results);
      int verarbeitet = 0;
      while (durchlauf.next())
      {
        // Die Kopfzeile zählt im ResultSet nicht mit, in der CSV-Datei schon
        anz = results.getRow() + 1;
        verarbeitet++;
        monitor.setPercentComplete(verarbeitet * 100 / zeilen);

        String id = null;
        String tmpId = null;
        Integer integerId = null;
        try
        {
          tmpId = results.getString("id");
        }
        catch (SQLException ignore)
        {
        }

        try
        {
          if (tmpId != null && !tmpId.isBlank())
          {
            integerId = Integer.parseInt(tmpId);
            if (integerId > 0)
            {
              // Wenn die Spalte id existiert und ein existierendes Mitglied
              // adressiert, sollen bestehende Mitglieder überschrieben werden,
              // dann nehmen wir die ID
              id = tmpId;
            }
            else if (durchlauf.istLokaleIdVergeben(integerId))
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Mitglied ID " + tmpId
                      + " wurde bereits bei einem anderen Mitglied verwendet.");
            }
          }
        }
        catch (NumberFormatException ex)
        {
          throw new ApplicationException("Zeile " + anz + ": Mitglied ID "
              + tmpId + " ist keine gültige Integer Zahl.");
        }

        Mitglied m = null;
        try
        {
          m = (Mitglied) Einstellungen.getDBService()
              .createObject(Mitglied.class, id);
        }
        catch (ObjectNotFoundException e)
        {
          throw new ApplicationException(
              "Zeile " + anz + ": Mitglied mit ID " + id + " nicht vorhanden.");
        }
        try
        {
          String mitgliedstyp = results.getString("adresstyp");
          if (mitgliedstyp != null && mitgliedstyp.length() != 0)
          {
            try
            {
              Mitgliedstyp mt = (Mitgliedstyp) Einstellungen.getDBService()
                  .createObject(Mitgliedstyp.class, mitgliedstyp);
              m.setMitgliedstyp(Long.valueOf(mt.getID()));
            }
            catch (ObjectNotFoundException e)
            {
              throw new ApplicationException("Zeile " + anz
                  + ": Adresstyp nicht vorhanden: " + mitgliedstyp);
            }
          }
          else
            m.setMitgliedstyp(Long.valueOf(Mitgliedstyp.MITGLIED));
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Wenn Adresstyp nicht vorhanden speichern wir es als Mitglied
            m.setMitgliedstyp(Long.valueOf(Mitgliedstyp.MITGLIED));
          }
        }

        try
        {
          String personenart = results.getString("personenart");
          if (personenart != null && personenart.length() != 0)
          {
            m.setPersonenart(personenart);
          }
          else
            m.setPersonenart("N");
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Wenn Personenart nicht vorhanden speichern wir es als natürliche
            // Person
            m.setPersonenart("N");
          }
        }

        try
        {
          String adressierungszusatz = results.getString("adressierungszusatz");
          m.setAdressierungszusatz(adressierungszusatz);
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler parameter, ignorieren wir
            m.setAdressierungszusatz("");
          }
        }

        if (m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
        {
          try
          {
            String eintritt = results.getString("eintritt");
            if (eintritt != null && eintritt.length() != 0)
            {
              m.setEintritt(parseDatum(eintritt, "eintritt", anz, monitor));
            }
            else if ((Boolean) Einstellungen
                .getEinstellung(Property.EINTRITTSDATUMPFLICHT))
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Mitglied muss ein Eintrittsdatum haben!"
                      + Pflichtfeld.EINTRITT.getHinweis());
            }

          }
          catch (SQLException e)
          {
            if (id == null && (Boolean) Einstellungen
                .getEinstellung(Property.EINTRITTSDATUMPFLICHT))
            {
              throw spalteFehlt("Mitglied muss ein Eintrittsdatum haben!",
                  Pflichtfeld.EINTRITT);
            }
          }
        }

        try
        {
          String austritt = results.getString("austritt");
          if (austritt != null && austritt.length() != 0)
          {
            Date austrittsdatum = parseDatum(austritt, "austritt", anz, monitor);
            if (m.getEintritt() != null
                && austrittsdatum.before(m.getEintritt()))
              throw new ApplicationException("Zeile " + anz
                  + ": Austritt kann nicht vor Eintritt liegen");
            m.setAustritt(austrittsdatum);
          }
        }
        catch (SQLException e)
        {
          // Optionaler parameter, ignorieren wir
        }

        try
        {
          String anrede = results.getString("anrede");
          m.setAnrede(anrede);
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler parameter, ignorieren wir
            m.setAnrede("");
          }
        }

        try
        {
          // Beitragsgruppe nur bei Mitgliedern möglich
          if (m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
          {
            String beitragsgruppe = results.getString("beitragsgruppe");
            DBIterator<Beitragsgruppe> it = Einstellungen.getDBService()
                .createList(Beitragsgruppe.class);
            it.addFilter("bezeichnung = ?", beitragsgruppe);
            it.addFilter("IFNULL(sekundaer, 0) IS FALSE");
            if (!it.hasNext())
              throw new ApplicationException("Zeile " + anz
                  + ": Beitragsgruppe nicht gefunden: " + beitragsgruppe);
            Beitragsgruppe bg = (Beitragsgruppe) it.next();
            if (it.hasNext())
              throw new ApplicationException("Beitragsgruppe mit dem Namen "
                  + beitragsgruppe + " ist mehrfach vorhanden");
            m.setBeitragsgruppe(bg);
            if (bg.getBeitragsArt() != ArtBeitragsart.FAMILIE_ANGEHOERIGER)
            {
              m.setVollZahlerID(null);
            }
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            throw spalteFehlt("Beitragsgruppe fehlt.",
                Pflichtfeld.BEITRAGSGRUPPE);
          }
        }

        // Vollzahler nur bei Mitgliedern und Beitragsgruppe
        // Familenangehörigen möglich
        if (m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED)
            && m.getBeitragsgruppe()
                .getBeitragsArt() == ArtBeitragsart.FAMILIE_ANGEHOERIGER)
        {
          String zahlerId = durchlauf.getVollzahlerId();
          if (zahlerId != null && !zahlerId.isBlank())
          {
            DBIterator<Mitglied> it = Einstellungen.getDBService()
                .createList(Mitglied.class);
            it.addFilter("id = ?", zahlerId);
            if (!it.hasNext())
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Vollzahler nicht gefunden: " + zahlerId);
            }
            m.setVollZahlerID(Long.parseLong(zahlerId));
          }
          else
          {
            if (id == null)
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Vollzahler Id ist nicht gesetzt. ");
            }
          }
        }

        try
        {
          if ((Boolean) Einstellungen
              .getEinstellung(Property.INDIVIDUELLEBEITRAEGE))
          {
            String individuellerBeitrag = results
                .getString("individuellerbeitrag");
            if (individuellerBeitrag != null
                && !individuellerBeitrag.isBlank())
            {
              individuellerBeitrag = individuellerBeitrag.replace(",", ".");
              m.setIndividuellerBeitrag(new BigDecimal(individuellerBeitrag)
                  .setScale(2, RoundingMode.HALF_UP));
            }
            else
            {
              m.setIndividuellerBeitrag(null);
            }
          }
        }
        catch (SQLException e)
        {
          // Optionaler parameter, ignorieren wir
        }

        try
        {
          String zahlungsweg = results.getString("zahlungsweg");
          if (zahlungsweg != null && zahlungsweg.length() != 0)
          {
            if (Zahlungsweg
                .get(ganzzahl(zahlungsweg, "zahlungsweg", anz)) == null)
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Zahlungsweg ungültig: " + zahlungsweg);
            }
            m.setZahlungsweg(Integer.parseInt(zahlungsweg));
          }
          else
          {
            m.setZahlungsweg(
                (Integer) Einstellungen.getEinstellung(Property.ZAHLUNGSWEG));
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Wenn nicht vorhanden Standartwert aus Einstellungen nehmen
            m.setZahlungsweg(
                (Integer) Einstellungen.getEinstellung(Property.ZAHLUNGSWEG));
          }
        }

        try
        {
          if ((Integer) Einstellungen.getEinstellung(
              Property.BEITRAGSMODEL) == Beitragsmodel.MONATLICH12631.getKey())
          {
            String zahlungsrhythmus = results.getString("zahlungsrhythmus");
            if (zahlungsrhythmus != null && zahlungsrhythmus.length() != 0)
            {
              try
              {
                if (Zahlungsrhythmus
                    .get(Integer.parseInt(zahlungsrhythmus)) == null)
                  throw new ApplicationException("Zeile " + anz
                      + ": Ungültiger Zahlungsrythmus: " + zahlungsrhythmus);
                m.setZahlungsrhythmus(Integer.parseInt(zahlungsrhythmus));
              }
              catch (NumberFormatException e)
              {
                // Eventuell ist es der Text statt der Nummer
                boolean found = false;
                for (Zahlungsrhythmus z : Zahlungsrhythmus.getArray())
                {
                  if (z.getText().toLowerCase()
                      .equals(zahlungsrhythmus.toLowerCase()))
                  {
                    m.setZahlungsrhythmus(z.getKey());
                    found = true;
                  }
                }
                if (!found)
                  throw new ApplicationException("Zeile " + anz
                      + ": Ungültiger Zahlungsrythmus: " + zahlungsrhythmus);
              }
            }
            else
            {
              m.setZahlungsrhythmus((Integer) Einstellungen
                  .getEinstellung(Property.ZAHLUNGSRHYTMUS));
            }
          }
          else
            m.setZahlungsrhythmus((Integer) Einstellungen
                .getEinstellung(Property.ZAHLUNGSRHYTMUS));
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // wenn nicht den Wert aus den Properties als default nehmen
            m.setZahlungsrhythmus((Integer) Einstellungen
                .getEinstellung(Property.ZAHLUNGSRHYTMUS));
          }
        }

        try
        {
          if ((Integer) Einstellungen.getEinstellung(
              Property.BEITRAGSMODEL) == Beitragsmodel.FLEXIBEL.getKey())
          {
            String zahlungstermin = results.getString("zahlungstermin");
            if (zahlungstermin != null && zahlungstermin.length() != 0)
            {
              if (Zahlungstermin.getByKey(
                  ganzzahl(zahlungstermin, "zahlungstermin", anz)) == null)
              {
                throw new ApplicationException("Zeile " + anz
                    + ": Ungültiger Zahlungstermin: " + zahlungstermin);
              }
              m.setZahlungstermin(Integer.parseInt(zahlungstermin));
            }
            else
            {
              m.setZahlungstermin(Zahlungstermin.MONATLICH.getKey());
            }
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // wenn nicht vorhanden Monatlich als default nehmen
            m.setZahlungstermin(Zahlungstermin.MONATLICH.getKey());
          }
        }

        try
        {
          String mandatdatum = results.getString("mandatdatum");
          if (mandatdatum != null && mandatdatum.length() != 0)
          {
            m.setMandatDatum(parseDatum(mandatdatum, "mandatdatum", anz, monitor));
          }
          else if (m.getZahlungsweg() == Zahlungsweg.BASISLASTSCHRIFT)
          {
            throw new ApplicationException("Zeile " + anz
                + ": Mandatdatum fehlt" + Pflichtfeld.MANDATDATUM.getHinweis());
          }
        }
        catch (SQLException e)
        {
          // Nur bei Zahlungsweg Lastschrift pflicht
          if (id == null && m.getZahlungsweg() == Zahlungsweg.BASISLASTSCHRIFT)
          {
            throw spalteFehlt("Mandatdatum fehlt.", Pflichtfeld.MANDATDATUM);
          }
        }

        try
        {
          String mandatversion = results.getString("mandatversion");
          if (mandatversion != null && mandatversion.length() != 0)
          {
            m.setMandatVersion(ganzzahl(mandatversion, "mandatversion", anz));
          }
          else
          {
            m.setMandatVersion(0);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            m.setMandatVersion(0);
          }
        }

        if ((Integer) Einstellungen.getEinstellung(
            Property.SEPAMANDATIDSOURCE) == SepaMandatIdSource.INDIVIDUELL
            || ((Integer) Einstellungen.getEinstellung(
                Property.SEPAMANDATIDSOURCE) == SepaMandatIdSource.EXTERNE_MITGLIEDSNUMMER)
                && !m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
        {
          try
          {
            String mandatid = results.getString("mandatid");
            if (mandatid != null && mandatid.length() != 0)
            {
              m.setMandatID(mandatid);
            }
            else if (m.getZahlungsweg() == Zahlungsweg.BASISLASTSCHRIFT)
            {
              throw new ApplicationException("Zeile " + anz + ": MandatId fehlt"
                  + Pflichtfeld.MANDATID.getHinweis());
            }
          }
          catch (SQLException e)
          {
            // Nur bei Zahlungsweg Lastschrift pflicht
            if (id == null
                && m.getZahlungsweg() == Zahlungsweg.BASISLASTSCHRIFT)
            {
              throw spalteFehlt("MandatId fehlt.", Pflichtfeld.MANDATID);
            }
          }
        }

        try
        {
          String iban = results.getString("iban");
          if (iban != null && iban.length() != 0)
          {
            try
            {
              IBAN i = new IBAN(iban.toUpperCase());
              m.setIban(i.getIBAN());
            }
            catch (SEPAException e)
            {
              if (e.getFehler() == SEPAException.Fehler.UNGUELTIGES_LAND)
              {
                throw new ApplicationException("Zeile " + anz
                    + ": IBAN Ungültiges Land: " + e.getMessage());
              }
              else
              {
                throw new ApplicationException(
                    "Zeile " + anz + ": " + e.getMessage());
              }
            }
          }
          else if (m.getZahlungsweg() == Zahlungsweg.BASISLASTSCHRIFT)
          {
            throw new ApplicationException("Zeile " + anz + ": IBAN fehlt"
                + Pflichtfeld.IBAN.getHinweis());
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            m.setIban("");
            if (m.getZahlungsweg() == Zahlungsweg.BASISLASTSCHRIFT)
            {
              throw spalteFehlt("IBAN fehlt.", Pflichtfeld.IBAN);
            }
          }
        }

        try
        {
          String bic = results.getString("bic");
          if (bic != null && bic.length() != 0)
          {
            m.setBic(bic);
          }
          else
          {
            if (m.getBic().isEmpty() && m.getIban() != null
                && m.getIban().length() > 0)
            {
              IBAN i = new IBAN(m.getIban());
              m.setBic(i.getBIC());
            }
          }
        }
        catch (SQLException e)
        {
          // Optionaler Parameter
          if (id == null)
          {
            m.setBic("");
            if (m.getBic().isEmpty() && m.getIban() != null
                && m.getIban().length() != 0)
            {
              IBAN i = new IBAN(m.getIban());
              m.setBic(i.getBIC());
            }
          }
        }

        try
        {
          String email = results.getString("email");
          if (email != null && email.length() != 0)
          {
            try
            {
              EmailValidator.isValid(email);
            }
            catch (AddressException e)
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Ungültige Email-Adresse: " + email + " : "
                      + e.getMessage());
            }
            m.setEmail(email);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setEmail("");
          }
        }

        if ((Boolean) Einstellungen
            .getEinstellung(Property.EXTERNEMITGLIEDSNUMMER)
            && m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
        {
          try
          {
            String externemitgliedsnummer = results
                .getString("externemitgliedsnummer");
            if (externemitgliedsnummer != null
                && externemitgliedsnummer.length() != 0)
            {
              m.setExterneMitgliedsnummer(externemitgliedsnummer);
            }
            else
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Externe Mitgliedsnummer fehlt"
                      + Pflichtfeld.EXTERNEMITGLIEDSNUMMER.getHinweis());
            }
          }
          catch (SQLException e)
          {
            throw spalteFehlt("Externe Mitgliedsnummer fehlt.",
                Pflichtfeld.EXTERNEMITGLIEDSNUMMER);
          }
        }
        else
        {
          if (id == null)
          {
            m.setExterneMitgliedsnummer(null);
          }
        }

        try
        {
          String geburtsdatum = results.getString("geburtsdatum");
          if (geburtsdatum != null && geburtsdatum.length() != 0)
          {
            Date geburt = parseDatum(geburtsdatum, "geburtsdatum", anz,
                monitor);
            if (geburt.after(new Date()))
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Geburtsdatum liegt in der Zukunft");
            }
            m.setGeburtsdatum(geburt);
          }
          else if (((Boolean) Einstellungen
              .getEinstellung(Property.GEBURTSDATUMPFLICHT)
              && m.getPersonenart().equalsIgnoreCase("n")
              && m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
              || ((Boolean) Einstellungen
                  .getEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT)
                  && m.getPersonenart().equalsIgnoreCase("n") && !m
                      .getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED)))
          {
            throw new ApplicationException(
                "Zeile " + anz + ": Geburtsdatum fehlt"
                    + Pflichtfeld.GEBURTSDATUM.getHinweis());
          }
        }
        catch (SQLException e)
        {
          if (id == null
              && ((Boolean) Einstellungen
                  .getEinstellung(Property.GEBURTSDATUMPFLICHT)
                  && m.getPersonenart().equalsIgnoreCase("n")
                  && m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
              || ((Boolean) Einstellungen
                  .getEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT)
                  && m.getPersonenart().equalsIgnoreCase("n") && !m
                      .getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED)))
          {
            throw spalteFehlt("Geburtsdatum fehlt.", Pflichtfeld.GEBURTSDATUM);
          }
        }

        try
        {
          String geschlecht = results.getString("geschlecht");
          if (geschlecht != null && geschlecht.length() != 0)
          {
            if (!geschlecht.toLowerCase().equals("m")
                && !geschlecht.toLowerCase().equals("w")
                && !geschlecht.toLowerCase().equals("o"))
              throw new ApplicationException(
                  "Zeile " + anz + ": Ungültiges Geschlecht: " + geschlecht);
            m.setGeschlecht(geschlecht.toLowerCase());
          }
          else
            m.setGeschlecht("o");
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            m.setGeschlecht("o");
          }
        }

        try
        {
          String ktoiname = results.getString("kontoinhaber");
          if (ktoiname != null && ktoiname.length() != 0)
          {
            m.setKontoinhaber(ktoiname);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setKontoinhaber("");
          }
        }

        try
        {
          String kuendigung = results.getString("kuendigung");
          if (kuendigung != null && kuendigung.length() != 0)
          {
            Date datum = datumOderWarnung(kuendigung, "kuendigung", anz,
                monitor);
            if (datum != null)
            {
              m.setKuendigung(datum);
            }
          }
        }
        catch (SQLException e)
        {
          // Optionaler Parameter
        }

        try
        {
          String sterbetag = results.getString("sterbetag");
          if (sterbetag != null && sterbetag.length() != 0)
          {
            Date datum = datumOderWarnung(sterbetag, "sterbetag", anz, monitor);
            if (datum != null)
            {
              m.setSterbetag(datum);
            }
          }
        }
        catch (SQLException e)
        {
          // Optionaler Parameter
        }

        try
        {
          String name = results.getString("name");
          if (name != null && name.length() != 0)
          {
            m.setName(name);
          }
          else
          {
            throw new ApplicationException("Zeile " + anz + ": Name fehlt"
                + Pflichtfeld.NAME.getHinweis());
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            throw spalteFehlt("Name fehlt.", Pflichtfeld.NAME);
          }
        }

        try
        {
          String ort = results.getString("ort");
          m.setOrt(ort);
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setOrt("");
          }
        }

        try
        {
          String plz = results.getString("plz");
          m.setPlz(plz);
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setPlz("");
          }
        }

        try
        {
          String staat = results.getString("staat");
          if (staat != null && staat.length() != 0)
          {
            if (Staat.getByKey(staat.toUpperCase()) != null)
            {
              m.setStaat(staat.toUpperCase());
            }
            else if (Staat.getByText(staat.toUpperCase()) != null)
            {
              m.setStaat(Staat.getByText(staat.toUpperCase()).getKey());
            }
            else
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Staat nicht erkannt: " + staat);
            }
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setStaat("");
          }
        }

        try
        {
          String strasse = results.getString("strasse");
          m.setStrasse(strasse);
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setStrasse("");
          }
        }

        try
        {
          String telefondienstlich = results.getString("telefondienstlich");
          if (telefondienstlich != null && telefondienstlich.length() != 0)
          {
            m.setTelefondienstlich(telefondienstlich);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setTelefondienstlich("");
          }
        }

        try
        {
          String telefonprivat = results.getString("telefonprivat");
          if (telefonprivat != null && telefonprivat.length() != 0)
          {
            m.setTelefonprivat(telefonprivat);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setTelefonprivat("");
          }
        }

        try
        {
          String handy = results.getString("handy");
          if (handy != null && handy.length() != 0)
          {
            m.setHandy(handy);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setHandy("");
          }
        }

        try
        {
          String titel = results.getString("titel");
          if (titel != null && titel.length() != 0)
          {
            m.setTitel(titel);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setTitel("");
          }
        }

        try
        {
          String vermerk1 = results.getString("vermerk1");
          if (vermerk1 != null && vermerk1.length() != 0)
          {
            m.setVermerk1(vermerk1);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setVermerk1("");
          }
        }

        try
        {
          String vermerk2 = results.getString("vermerk2");
          if (vermerk2 != null && vermerk2.length() != 0)
          {
            m.setVermerk2(vermerk2);
          }
        }
        catch (SQLException e)
        {
          if (id == null)
          {
            // Optionaler Parameter
            m.setVermerk2("");
          }
        }

        try
        {
          String vorname = results.getString("vorname");
          if (vorname != null && vorname.length() != 0)
          {
            m.setVorname(vorname);
          }
          else if (m.getPersonenart().equalsIgnoreCase("n"))
          {
            throw new ApplicationException("Zeile " + anz + ": Vorname fehlt"
                + Pflichtfeld.VORNAME.getHinweis());
          }
        }
        catch (SQLException e)
        {
          if (id == null && m.getPersonenart().equalsIgnoreCase("n"))
          {
            throw spalteFehlt("Vorname fehlt.", Pflichtfeld.VORNAME);
          }
        }

        // Eigenschaften prüfen
        try
        {
          m.checkEigenschaften(new EigenschaftenNode(m, eigenschaftList));
        }
        catch (RemoteException | ApplicationException ex)
        {
          throw new ApplicationException(
              "Zeile " + anz + ": " + ex.getMessage());
        }

        if (id == null)
        {
          m.setEingabedatum();
        }
        m.setLetzteAenderung();
        try
        {
          m.store();
        }
        catch (ApplicationException ae)
        {
          throw new ApplicationException(
              "Zeile " + anz + ": " + ae.getMessage());
        }
        // Mitglied der Zeile und lokale Id für spätere Referenzen merken
        durchlauf.gespeichert(anz, integerId, m.getID());

        for (Felddefinition f : zusfeldList)
        {
          String inhalt = results.getString("zusatzfeld_" + f.getName());

          Zusatzfelder zusatzfeld = null;
          // Bei vorhandenen Mitgliedern bereits vorhandenes Zusatzfeld suchen
          if (id != null)
          {
            DBIterator<Zusatzfelder> itZusatzfeld = Einstellungen.getDBService()
                .createList(Zusatzfelder.class);
            itZusatzfeld.addFilter("mitglied = ?", m.getID());
            itZusatzfeld.addFilter("felddefinition = ? ", f.getID());
            if (itZusatzfeld.hasNext())
            {
              zusatzfeld = itZusatzfeld.next();
            }
          }
          if (inhalt.length() != 0)
          {
            if (zusatzfeld == null)
            {
              zusatzfeld = (Zusatzfelder) Einstellungen.getDBService()
                  .createObject(Zusatzfelder.class, null);
              zusatzfeld.setMitglied(Integer.parseInt(m.getID()));
              zusatzfeld.setFelddefinition(Integer.parseInt(f.getID()));
            }

            switch (f.getDatentyp())
            {
              case Datentyp.DATUM:
                zusatzfeld.setFeldDatum(
                    parseDatum(inhalt, "zusatzfeld_" + f.getName(), anz, monitor));
                break;
              case Datentyp.GANZZAHL:
                try
                {
                  zusatzfeld.setFeldGanzzahl(Integer.parseInt(inhalt));
                }
                catch (NumberFormatException e)
                {
                  throw new ApplicationException("Zeile " + anz
                      + ": ungültiges Datenformat für zusatzfeld_" + f.getName()
                      + ": " + inhalt);
                }
                break;
              case Datentyp.JANEIN:
                if (inhalt.equalsIgnoreCase("true")
                    || inhalt.equalsIgnoreCase("ja")
                    || inhalt.equalsIgnoreCase("x"))
                {
                  zusatzfeld.setFeldJaNein(true);
                }
                else if (inhalt.equalsIgnoreCase("false")
                    || inhalt.equalsIgnoreCase("nein"))
                {
                  zusatzfeld.setFeldJaNein(false);
                }
                else
                {
                  throw new ApplicationException("Zeile " + anz
                      + ": ungültiges Datenformat für zusatzfeld_" + f.getName()
                      + ": " + inhalt);
                }
                break;
              case Datentyp.WAEHRUNG:
                inhalt = inhalt.replace(",", ".");
                try
                {
                  zusatzfeld.setFeldWaehrung(new BigDecimal(inhalt));
                }
                catch (NumberFormatException e)
                {
                  throw new ApplicationException("Zeile " + anz
                      + ": ungültiges Datenformat für zusatzfeld_" + f.getName()
                      + ": " + inhalt);
                }
                break;
              case Datentyp.ZEICHENFOLGE:
                zusatzfeld.setFeld(inhalt);
                break;
            }
            zusatzfeld.store();
          }
          // Wenn bei Existierenden Mitgliedern das Zusatzfeld in der
          // Importdatei leer ist, wird es gelöscht
          else if (id != null && zusatzfeld != null)
          {
            zusatzfeld.delete();
          }
        }

        for (Eigenschaft e : eigenschaftList)
        {
          String inhalt = results
              .getString("eigenschaft_" + e.getBezeichnung());
          // Bei vorhandenen Mitgliedern bereits vorhandene Eigenschaft suchen
          Eigenschaften eigenschaften = null;
          if (id != null)
          {
            DBIterator<Eigenschaften> itEigenschaften = Einstellungen
                .getDBService().createList(Eigenschaften.class);
            itEigenschaften.addFilter("mitglied = ?", m.getID());
            itEigenschaften.addFilter("eigenschaft = ? ", e.getID());
            if (itEigenschaften.hasNext())
            {
              eigenschaften = itEigenschaften.next();
            }
          }
          if (inhalt.length() != 0 && !inhalt.equalsIgnoreCase("false")
              && !inhalt.equalsIgnoreCase("nein")
              && !inhalt.equalsIgnoreCase("0"))
          {
            if (eigenschaften == null)
            {
              eigenschaften = (Eigenschaften) Einstellungen.getDBService()
                  .createObject(Eigenschaften.class, null);
              eigenschaften.setMitglied(m.getID());
              eigenschaften.setEigenschaft(e.getID());
              eigenschaften.store();
            }
          }
          // Vorhandene Eigenschaft ggf. entfernen
          else if (id != null && eigenschaften != null)
          {
            eigenschaften.delete();
          }
        }
        // Sekundaere-Beitragsgruppe nur bei Mitgliedern möglich
        if (m.getMitgliedstyp().getID().equals(Mitgliedstyp.MITGLIED))
        {
          for (Beitragsgruppe bg : sekundaerList)
          {
            String inhalt = results
                .getString("sekundaer_" + bg.getBezeichnung());
            SekundaereBeitragsgruppe sekundaer = null;
            if (id != null)
            {
              DBIterator<SekundaereBeitragsgruppe> itSekundaer = Einstellungen
                  .getDBService().createList(SekundaereBeitragsgruppe.class);
              itSekundaer.addFilter("mitglied = ?", m.getID());
              itSekundaer.addFilter("beitragsgruppe = ? ", bg.getID());
              if (itSekundaer.hasNext())
              {
                sekundaer = itSekundaer.next();
              }
            }
            if (inhalt.length() != 0 && !inhalt.equalsIgnoreCase("false")
                && !inhalt.equalsIgnoreCase("nein")
                && !inhalt.equalsIgnoreCase("0"))
            {
              if (sekundaer == null)
              {
                sekundaer = (SekundaereBeitragsgruppe) Einstellungen
                    .getDBService()
                    .createObject(SekundaereBeitragsgruppe.class, null);
                sekundaer.setMitglied(Integer.parseInt(m.getID()));
                sekundaer.setBeitragsgruppe(Integer.parseInt(bg.getID()));
                sekundaer.store();
              }
            }
            // Ggf. vorhandene Sekundäre Beitragsgruppe entfernen
            else if (id != null && sekundaer != null)
            {
              sekundaer.delete();
            }
          }
        }
        String text = "";
        if (id == null)
        {
          text = "Mitglied %s importiert.";
        }
        else
        {
          text = "Mitglied %s geändert.";
        }
        monitor.setStatusText(
            String.format(text, Adressaufbereitung.getNameVorname(m)));
      }

      // Jetzt werden die abweichenden Zahler Referenzen gesetzt. Das geht erst
      // jetzt, weil sie auf jedes Mitglied der Datei zeigen können.
      for (int zeile : durchlauf.getAbweichendeZeilen())
      {
        anz = zeile;
        results.absolute(zeile - 1);
        String abweichenderZahler = results.getString("abweichende_zahlerid");
        try
        {
          Integer intId = Integer.parseInt(abweichenderZahler);
          if (intId < 0)
          {
            String alteId = abweichenderZahler;
            abweichenderZahler = durchlauf.getEchteId(intId);
            if (abweichenderZahler == null)
            {
              throw new ApplicationException(
                  "Zeile " + anz + ": Abweichender Zahler für Id " + alteId
                      + " nicht gefunden.");
            }
          }
        }
        catch (NumberFormatException ex)
        {
          throw new ApplicationException(
              "Zeile " + anz + ": Abweichender Zahler Id " + abweichenderZahler
                  + " ist keine gültige Integer Zahl.");
        }
        String id = durchlauf.getIdDerZeile(anz);
        DBIterator<Mitglied> it = Einstellungen.getDBService()
            .createList(Mitglied.class);
        it.addFilter("id = ?", abweichenderZahler);
        if (!it.hasNext())
        {
          throw new ApplicationException("Zeile " + anz
              + ": Abweichenden Zahler nicht gefunden: " + abweichenderZahler);
        }
        Mitglied m = (Mitglied) Einstellungen.getDBService()
            .createObject(Mitglied.class, id);
        m.setAbweichenderZahlerID(Long.parseLong(abweichenderZahler));
        try
        {
          m.store();
        }
        catch (ApplicationException ae)
        {
          throw new ApplicationException(
              "Zeile " + anz + ": " + ae.getMessage());
        }
      }

      results.close();
      stmt.close();
      conn.close();
      DBTransaction.commit();
      monitor.setPercentComplete(100);
      monitor.setStatusText("Import komplett abgeschlossen.");
    }
    catch (Exception e)
    {
      DBTransaction.rollback();
      Logger.error("Fehler", e);
      // Nicht nur protokollieren, sonst meldet der Dialog einen Erfolg
      throw new ApplicationException("Import abgebrochen: " + e.getMessage(),
          e);
    }
  }

  private enum Pflichtfeld
  {
    NAME("name", "Pflichtfeld"),
    VORNAME("vorname", "Pflichtfeld bei natürlichen Personen"),
    BEITRAGSGRUPPE("beitragsgruppe", "Pflichtfeld bei Mitgliedern"),
    EINTRITT("eintritt", "Pflichtfeld laut Einstellungen"),
    GEBURTSDATUM("geburtsdatum", "Pflichtfeld laut Einstellungen"),
    EXTERNEMITGLIEDSNUMMER("externemitgliedsnummer",
        "Pflichtfeld laut Einstellungen"),
    IBAN("iban", "Pflichtfeld bei Basislastschrift"),
    MANDATID("mandatid", "Pflichtfeld bei Basislastschrift"),
    MANDATDATUM("mandatdatum", "Pflichtfeld bei Basislastschrift");

    private final String spalte;

    private final String hinweis;

    Pflichtfeld(String spalte, String hinweis)
    {
      this.spalte = spalte;
      this.hinweis = hinweis;
    }

    String getSpalte()
    {
      return spalte;
    }

    /** Hinweis in Klammern zum Anhängen an eine Fehlermeldung. */
    String getHinweis()
    {
      return " (" + hinweis + ")";
    }
  }

  private static ApplicationException spalteFehlt(String meldung,
      Pflichtfeld feld)
  {
    return new ApplicationException(
        meldung + " Pflichtspalte fehlt in der Datei: " + feld.getSpalte());
  }

  private static int ganzzahl(String wert, String spalte, int zeile)
      throws ApplicationException
  {
    try
    {
      return Integer.parseInt(wert);
    }
    catch (NumberFormatException e)
    {
      throw new ApplicationException(
          "Zeile " + zeile + ": " + spalte + " ist keine ganze Zahl: " + wert);
    }
  }

  /**
   * Nennt Spalten, deren Inhalt nicht übernommen wird, zum Beispiel wegen eines
   * Tippfehlers oder weil das Zusatzfeld noch nicht angelegt ist.
   */
  private static void meldeUnbekannteSpalten(ResultSetMetaData meta,
      List<Felddefinition> zusatzfelder, List<Eigenschaft> eigenschaften,
      List<Beitragsgruppe> sekundaere, ProgressMonitor monitor)
      throws SQLException, RemoteException
  {
    Set<String> bekannt = new HashSet<>(WEITERE_SPALTEN);
    for (Pflichtfeld feld : Pflichtfeld.values())
    {
      bekannt.add(feld.getSpalte());
    }
    for (Felddefinition f : zusatzfelder)
    {
      bekannt.add(("zusatzfeld_" + f.getName()).toLowerCase(Locale.ROOT));
    }
    for (Eigenschaft e : eigenschaften)
    {
      bekannt.add(
          ("eigenschaft_" + e.getBezeichnung()).toLowerCase(Locale.ROOT));
    }
    for (Beitragsgruppe bg : sekundaere)
    {
      bekannt
          .add(("sekundaer_" + bg.getBezeichnung()).toLowerCase(Locale.ROOT));
    }
    for (int i = 1; i <= meta.getColumnCount(); i++)
    {
      String spalte = meta.getColumnLabel(i);
      if (!bekannt.contains(spalte.toLowerCase(Locale.ROOT)))
      {
        monitor.log("Unbekannte Spalte, wird nicht importiert: " + spalte);
      }
    }
  }

  /**
   * Bestimmt vorab die Reihenfolge der Zeilen und merkt sich beim Import, aus
   * welcher Zeile welches Mitglied entstanden ist. Der Zustand gehört zu einem
   * Import, es gibt keine statischen Daten.
   * <p>
   * Ein Familienangehöriger braucht beim Speichern seinen Vollzahler. Deshalb
   * werden zuerst alle Zeilen ohne voll_zahlerid verarbeitet, danach die Zeilen
   * mit voll_zahlerid. Die voll_zahlerid wird dabei einmal vorab geprüft, so
   * dass Fehler vor dem ersten Speichern gemeldet werden. Die Zeilennummern in
   * den Meldungen sind immer die Zeilen der Datei. Die abweichenden Zahler
   * werden erst nach allen Mitgliedern gesetzt, siehe getAbweichendeZeilen().
   */
  static class ZeilenDurchlauf
  {
    private final ResultSet results;

    /** Namen der Spalten der Datei in Kleinschreibung */
    private final Set<String> spalten = new HashSet<>();

    /** Zeilen in der Reihenfolge, in der sie verarbeitet werden */
    private final List<Integer> reihenfolge = new ArrayList<>();

    /** Zeilen mit einem abweichenden Zahler in der Reihenfolge der Datei */
    private final List<Integer> abweichendeZeilen = new ArrayList<>();

    /**
     * Art der Beitragsgruppe nach Bezeichnung, jede Gruppe wird nur einmal
     * gelesen
     */
    private final Map<String, ArtBeitragsart> beitragsarten = new HashMap<>();

    /** Lokale (negative) Id der Datei -> echte Id */
    private final Map<Integer, String> lokaleIds = new HashMap<>();

    /** Zeile -> echte Id des Mitglieds, das aus der Zeile entstanden ist */
    private final Map<Integer, String> zeilenIds = new HashMap<>();

    private int position = 0;

    ZeilenDurchlauf(ResultSet results)
        throws SQLException, ApplicationException, RemoteException
    {
      this.results = results;
      ResultSetMetaData meta = results.getMetaData();
      for (int i = 1; i <= meta.getColumnCount(); i++)
      {
        spalten.add(meta.getColumnLabel(i).toLowerCase(Locale.ROOT));
      }
      planen();
    }

    /** Liefert die nächste Zeile in der Reihenfolge der Verarbeitung. */
    boolean next() throws SQLException
    {
      if (position >= reihenfolge.size())
      {
        return false;
      }
      return results.absolute(reihenfolge.get(position++) - 1);
    }

    int size()
    {
      return reihenfolge.size();
    }

    /** Zeilen mit abweichendem Zahler, in der Reihenfolge der Datei. */
    List<Integer> getAbweichendeZeilen()
    {
      return abweichendeZeilen;
    }

    /** Wurde die lokale Id schon bei einem anderen Mitglied verwendet? */
    boolean istLokaleIdVergeben(int lokaleId)
    {
      return lokaleIds.containsKey(lokaleId);
    }

    /**
     * Merkt sich das gespeicherte Mitglied der Zeile und, bei negativer Id, die
     * lokale Id.
     */
    void gespeichert(int zeile, Integer lokaleId, String echteId)
    {
      if (lokaleId != null && lokaleId < 0)
      {
        lokaleIds.put(lokaleId, echteId);
      }
      zeilenIds.put(zeile, echteId);
    }

    /** Echte Id des Mitglieds, das aus der Zeile entstanden ist. */
    String getIdDerZeile(int zeile)
    {
      return zeilenIds.get(zeile);
    }

    /** Echte Id zu einer lokalen Id oder null, wenn sie nicht vorkommt. */
    String getEchteId(int lokaleId)
    {
      return lokaleIds.get(lokaleId);
    }

    /**
     * Inhalt der Zelle der aktuellen Zeile, null wenn Spalte fehlt oder leer.
     */
    private String zelle(String spalte) throws SQLException
    {
      if (!spalten.contains(spalte))
      {
        return null;
      }
      String wert = results.getString(spalte);
      return wert == null || wert.isBlank() ? null : wert;
    }

    /**
     * Stehen in der aktuellen Zeile nur Trennzeichen? Excel schreibt solche
     * Zeilen, wenn unter den Daten einmal etwas stand.
     */
    private boolean istLeer() throws SQLException
    {
      for (String spalte : spalten)
      {
        if (zelle(spalte) != null)
        {
          return false;
        }
      }
      return true;
    }

    private void planen()
        throws SQLException, ApplicationException, RemoteException
    {
      List<Integer> ohneVollzahler = new ArrayList<>();
      List<Integer> mitVollzahler = new ArrayList<>();
      results.beforeFirst();
      while (results.next())
      {
        int zeile = results.getRow() + 1;
        String zahlerId = zelle("voll_zahlerid");
        if (istLeer())
        {
          continue;
        }
        if (zahlerId == null)
        {
          ohneVollzahler.add(zeile);
        }
        else
        {
          pruefeVollzahler(zeile, zahlerId);
          mitVollzahler.add(zeile);
        }
        if (zelle("abweichende_zahlerid") != null)
        {
          abweichendeZeilen.add(zeile);
        }
      }
      results.beforeFirst();
      reihenfolge.addAll(ohneVollzahler);
      reihenfolge.addAll(mitVollzahler);
    }

    /**
     * Prüft, ob die Zeile eine voll_zahlerid haben darf: nicht bei
     * Nicht-Mitgliedern und nur bei Beitragsgruppen der Art
     * Familienangehöriger.
     */
    private void pruefeVollzahler(int zeile, String zahlerId)
        throws SQLException, ApplicationException, RemoteException
    {
      String mitgliedstyp = zelle("adresstyp");
      if (mitgliedstyp != null && !mitgliedstyp.equals(Mitgliedstyp.MITGLIED))
      {
        throw new ApplicationException("Zeile " + zeile
            + ": Für Nicht-Mitglieder ist keine Vollzahler Id erlaubt: "
            + zahlerId);
      }
      // Ohne Spalte beitragsgruppe ändert die Zeile ein vorhandenes Mitglied
      String beitragsgruppe = zelle("beitragsgruppe");
      if (beitragsgruppe != null && beitragsart(zeile,
          beitragsgruppe) != ArtBeitragsart.FAMILIE_ANGEHOERIGER)
      {
        throw new ApplicationException("Zeile " + zeile
            + ": Vollzahler Id ist nur bei Beitragsgruppen der Art Familienangehöriger erlaubt: "
            + zahlerId);
      }
    }

    private ArtBeitragsart beitragsart(int zeile, String bezeichnung)
        throws ApplicationException, RemoteException
    {
      ArtBeitragsart art = beitragsarten.get(bezeichnung);
      if (art != null)
      {
        return art;
      }
      DBIterator<Beitragsgruppe> it = Einstellungen.getDBService()
          .createList(Beitragsgruppe.class);
      it.addFilter("bezeichnung = ?", bezeichnung);
      it.addFilter("IFNULL(sekundaer, 0) IS FALSE");
      if (!it.hasNext())
      {
        throw new ApplicationException("Zeile " + zeile
            + ": Beitragsgruppe nicht gefunden: " + bezeichnung);
      }
      Beitragsgruppe bg = (Beitragsgruppe) it.next();
      if (it.hasNext())
      {
        throw new ApplicationException("Beitragsgruppe mit dem Namen "
            + bezeichnung + " ist mehrfach vorhanden");
      }
      art = bg.getBeitragsArt();
      beitragsarten.put(bezeichnung, art);
      return art;
    }

    /**
     * Liefert die voll_zahlerid der aktuellen Zeile oder null, wenn die Spalte
     * fehlt oder leer ist. Bei negativer voll_zahlerid ersetzen wir sie durch
     * die echte Id des Mitglieds, das aus der Datei schon gespeichert wurde.
     */
    String getVollzahlerId() throws SQLException, ApplicationException
    {
      int zeile = results.getRow() + 1;
      String zahlerId = zelle("voll_zahlerid");
      if (zahlerId == null)
      {
        return null;
      }
      try
      {
        Integer integerId = Integer.parseInt(zahlerId);
        if (integerId < 0)
        {
          // Es wird ein Eintrag in der Import Datei adressiert. Wir holen uns
          // die echte id
          String alteId = zahlerId;
          zahlerId = lokaleIds.get(integerId);
          if (zahlerId == null)
          {
            throw new ApplicationException("Zeile " + zeile
                + ": Vollzahler für Id " + alteId + " nicht gefunden.");
          }
        }
      }
      catch (NumberFormatException ignore)
      {
        throw new ApplicationException("Zeile " + zeile + " : Vollzahler Id "
            + zahlerId + " ist keine gültige Integer Zahl.");
      }
      return zahlerId;
    }
  }

  /**
   * Ergänzt ein zweistelliges Jahr passend zur Spalte, zum Beispiel liegt ein
   * Geburtsdatum nie in der Zukunft.
   */
  private static String ergaenzeJahr(String wert, String spalte)
  {
    switch (spalte)
    {
      case "geburtsdatum":
      case "mandatdatum":
      case "sterbetag":
        return Datum.ergaenzeJahr(wert, 0);
      case "eintritt":
        return Datum.ergaenzeJahr(wert, 1);
      default:
        return Datum.ergaenzeJahr(wert, 20);
    }
  }

  /**
   * Liest ein Datum, das kein Pflichtfeld ist. Ist es ungültig, steht eine
   * Warnung im Protokoll und das Ergebnis ist null.
   */
  private static Date datumOderWarnung(String wert, String spalte, int zeile,
      ProgressMonitor monitor)
  {
    try
    {
      return parseDatum(wert, spalte, zeile, monitor);
    }
    catch (ApplicationException e)
    {
      monitor.log("Warnung: Zeile " + zeile + ": " + spalte + " \"" + wert
          + "\" ist kein gültiges Datum und wird nicht übernommen");
      return null;
    }
  }

  /** Liest ein Datum. Ein ergänztes Jahr steht als Hinweis im Protokoll. */
  private static Date parseDatum(String wert, String spalte, int zeile,
      ProgressMonitor monitor) throws ApplicationException
  {
    try
    {
      String ergaenzt = ergaenzeJahr(wert, spalte);
      Date datum = Datum.toDateStrict(ergaenzt);
      if (!ergaenzt.equals(wert))
      {
        monitor.log("Hinweis: Zeile " + zeile + ": " + spalte + " " + wert
            + " wird als " + ergaenzt + " übernommen");
      }
      return datum;
    }
    catch (ParseException e)
    {
      throw new ApplicationException("Zeile " + zeile
          + ": Ungültiges Datumsformat für " + spalte + ": " + wert);
    }
  }

  @Override
  public String getName()
  {
    return "CSV Mitglieder Import";
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType)
  {
    if (objectType != Mitglied.class)
    {
      return null;
    }
    IOFormat f = new IOFormat()
    {

      @Override
      public String getName()
      {
        return MitgliederImport.this.getName();
      }

      /**
       * @see de.willuhn.jameica.hbci.io.IOFormat#getFileExtensions()
       */
      @Override
      public String[] getFileExtensions()
      {
        return new String[] { "*.csv" };
      }
    };
    return new IOFormat[] { f };
  }
}
