/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 *
 **********************************************************************/
package de.jost_net.JVerein.util;

import java.rmi.RemoteException;
import java.util.Date;
import java.util.List;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.io.Adressbuch.Adressaufbereitung;
import de.jost_net.JVerein.keys.IntervallZusatzzahlung;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.OBanToo.SEPA.BIC;
import de.jost_net.OBanToo.SEPA.IBAN;
import de.jost_net.OBanToo.SEPA.SEPAException;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.util.ApplicationException;

/**
 * Auswahl und Prüfung von Zusatzbeträgen für die Abrechnung. Die Abrechnung
 * und die Fälligkeitsliste verwenden dieselben Funktionen, damit die Liste
 * zeigt, was die Abrechnung tun wird.
 */
public class ZusatzbetragUtil
{
  private ZusatzbetragUtil()
  {
  }

  /**
   * Liefert die Zusatzbeträge, die für eine Abrechnung in Frage kommen. Die
   * Datenbank filtert nur grob vor; ob ein Zusatzbetrag abgerechnet wird,
   * entscheidet {@link #wirdAbgerechnet(Zusatzbetrag, Date)}.
   *
   * @param stichtag
   *          Stichtag der Abrechnung, darf null sein
   */
  @SuppressWarnings("unchecked")
  public static List<Zusatzbetrag> getAbrechnenList(Date stichtag)
      throws RemoteException
  {
    DBIterator<Zusatzbetrag> list = Einstellungen.getDBService()
        .createList(Zusatzbetrag.class);
    // etwas vorfiltern um die Ergebnise zu reduzieren
    list.addFilter("(intervall != 0 or ausfuehrung is null)");
    if (stichtag != null)
    {
      list.addFilter("(endedatum is null or endedatum >= ?)", stichtag);
    }
    return PseudoIterator.asList(list);
  }

  /**
   * Liefert die Zusatzbeträge, deren Fälligkeit nicht nach dem übergebenen
   * Tag liegt und die für eine Abrechnung in Frage kommen. Wie bei
   * {@link #getAbrechnenList(Date)} filtert die Datenbank nur grob vor.
   */
  @SuppressWarnings("unchecked")
  public static List<Zusatzbetrag> getFaelligList(Date bis)
      throws RemoteException
  {
    DBIterator<Zusatzbetrag> list = Einstellungen.getDBService()
        .createList(Zusatzbetrag.class);
    list.addFilter("(intervall != 0 or ausfuehrung is null)");
    list.addFilter("faelligkeit <= ?", bis);
    return PseudoIterator.asList(list);
  }

  /**
   * Prüft, ob eine Abrechnung mit dem Stichtag den Zusatzbetrag abrechnet. Das
   * sind die Bedingungen des Vorfilters aus {@link #getAbrechnenList(Date)}
   * und {@link Zusatzbetrag#isAktiv(Date)}.
   */
  public static boolean wirdAbgerechnet(Zusatzbetrag z, Date stichtag)
      throws RemoteException
  {
    if (z.getIntervall().intValue() == IntervallZusatzzahlung.KEIN
        && z.getAusfuehrung() != null)
    {
      return false;
    }
    if (z.getEndedatum() != null && z.getEndedatum().before(stichtag))
    {
      return false;
    }
    return z.isAktiv(stichtag);
  }

  /**
   * Prüft, ob bei einem wiederkehrenden Zusatzbetrag außer der aktuellen
   * Fälligkeit auch schon die darauf folgende bis zum übergebenen Tag
   * abzurechnen ist.
   */
  public static boolean isMehrfachUeberfaellig(Zusatzbetrag z, Date bis)
      throws RemoteException
  {
    if (z.getIntervall().intValue() == IntervallZusatzzahlung.KEIN)
    {
      return false;
    }
    Date naechste = Datum.addInterval(z.getFaelligkeit(), z.getIntervall(),
        z.getStartdatum());
    if (naechste.after(bis))
    {
      return false;
    }
    return z.getEndedatum() == null || naechste.before(z.getEndedatum());
  }

  /**
   * @return wer den Zusatzbetrag zahlt: das Mitglied selbst oder sein Zahler
   */
  public static Mitglied getZahler(Zusatzbetrag z) throws RemoteException
  {
    Mitglied m = z.getMitglied();
    if (z.getMitgliedzahltSelbst())
    {
      return m;
    }
    return m.getZahler();
  }

  /**
   * @return der Zahlungsweg des Zusatzbetrags oder, wenn er keinen eigenen
   *         hat, der des Zahlers
   */
  public static Integer getZahlungsweg(Zusatzbetrag z, Mitglied zahler)
      throws RemoteException
  {
    if (z.getZahlungsweg() != null
        && z.getZahlungsweg().getKey() != Zahlungsweg.STANDARD)
    {
      return z.getZahlungsweg().getKey();
    }
    return zahler.getZahlungsweg();
  }

  /**
   * Prüft das Mandat des Zahlers einer Lastschrift.
   *
   * @throws ApplicationException
   *           wenn das Mandat fehlt oder nicht mehr gültig ist
   */
  public static void checkMandat(Mitglied zahler)
      throws RemoteException, ApplicationException
  {
    // Wenn nicht Basislastschrift, dann kein Check nötig
    if (zahler.getZahlungsweg() == null
        || zahler.getZahlungsweg() != Zahlungsweg.BASISLASTSCHRIFT)
    {
      return;
    }
    zahler.checkSEPA();
  }

  /**
   * Prüft BIC und IBAN des Zahlers einer Lastschrift für einen Zusatzbetrag.
   *
   * @throws SEPAException
   *           wenn BIC oder IBAN ungültig sind
   */
  public static void checkBankverbindung(Mitglied zahler)
      throws RemoteException, SEPAException
  {
    new BIC(zahler.getBic());
    new IBAN(zahler.getIban());
  }

  /**
   * Liefert das Mandatsdatum des Zahlers einer Lastschrift.
   *
   * @throws ApplicationException
   *           wenn beim Zahler kein Mandatsdatum eingetragen ist. Ohne dieses
   *           Datum kann keine Lastschrift erzeugt werden.
   */
  public static Date getMandatDatum(Mitglied zahler)
      throws RemoteException, ApplicationException
  {
    Date mandatdatum = zahler.getMandatDatum();
    if (mandatdatum == null)
    {
      throw new ApplicationException(
          "Für die Lastschrift fehlt das Mandat-Datum des Zahlers "
              + Adressaufbereitung.getNameVorname(zahler) + ".");
    }
    return mandatdatum;
  }

  /**
   * Prüft Mandat, BIC, IBAN und Mandatsdatum des Zahlers einer Lastschrift
   * für einen Zusatzbetrag, in der Reihenfolge der Abrechnung.
   *
   * @return die Fehlermeldung, mit der die Abrechnung den Zahler ablehnt, oder
   *         null, wenn sie ihn annimmt
   */
  public static String getLastschriftFehler(Mitglied zahler)
      throws RemoteException
  {
    try
    {
      checkMandat(zahler);
      checkBankverbindung(zahler);
      getMandatDatum(zahler);
    }
    catch (ApplicationException | SEPAException e)
    {
      return e.getMessage();
    }
    return null;
  }
}
