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

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Zusatzbetrag;

/**
 * Die Zusatzbeträge, die bis zum Sendehorizont abzurechnen sind, mit ihrem
 * Einzugstag. Die Liste wird bei jedem Aufruf aus den aktuellen Daten
 * berechnet; gespeichert wird nichts.
 */
public class Faelligkeitsliste
{
  public static final String MEHRFACH_UEBERFAELLIG = "Mehrfach überfällig";

  private final Date sendehorizont;

  private final List<FaelligerPosten> posten = new ArrayList<>();

  private final Set<Date> einzugstage = new HashSet<>();

  private final Set<String> lastschriften = new HashSet<>();

  private BigDecimal summeLastschriften = BigDecimal.ZERO;

  private int anzahlAbzurechnen = 0;

  private int anzahlOhneLastschrift = 0;

  private int anzahlMitHinweis = 0;

  /**
   * @param zusatzbetraege
   *          die Zusatzbeträge, die in Frage kommen
   * @param termine
   *          Sendehorizont und Einzugstage
   * @param zusammenfassen
   *          true, wenn je Zahler und Einzugstag eine Lastschrift entsteht
   *          (kompakte Abbuchung), false, wenn je Zusatzbetrag
   */
  public Faelligkeitsliste(List<Zusatzbetrag> zusatzbetraege,
      Einzugstermine termine, boolean zusammenfassen) throws RemoteException
  {
    sendehorizont = termine.getSendehorizont();
    for (Zusatzbetrag z : zusatzbetraege)
    {
      if (z.getFaelligkeit().after(sendehorizont))
      {
        continue;
      }
      Date einzugstag = termine.getEinzugstag(z.getFaelligkeit());
      if (!ZusatzbetragUtil.wirdAbgerechnet(z, einzugstag))
      {
        continue;
      }
      add(z, einzugstag, zusammenfassen);
    }
    Collections.sort(posten, (p1, p2) -> {
      int c = p1.getEinzugstag().compareTo(p2.getEinzugstag());
      if (c == 0)
      {
        c = p1.getFaelligkeit().compareTo(p2.getFaelligkeit());
      }
      return c;
    });
  }

  /**
   * @return die Fälligkeitsliste von heute mit den Werten aus den
   *         Einstellungen
   */
  public static Faelligkeitsliste laden() throws RemoteException
  {
    Einzugstermine termine = Einzugstermine.abHeute();
    boolean zusammenfassen = (Boolean) Einstellungen
        .getEinstellung(Property.FAELLIGKEITSLISTE_KOMPAKTEABBUCHUNG)
        || (Boolean) Einstellungen.getEinstellung(
            Property.FAELLIGKEITSLISTE_SOLLBUCHUNGENZUSAMMENFASSEN);
    return new Faelligkeitsliste(
        ZusatzbetragUtil.getFaelligList(termine.getSendehorizont()), termine,
        zusammenfassen);
  }

  private void add(Zusatzbetrag z, Date einzugstag, boolean zusammenfassen)
      throws RemoteException
  {
    Mitglied zahler = ZusatzbetragUtil.getZahler(z);
    Integer zw = ZusatzbetragUtil.getZahlungsweg(z, zahler);
    int zahlungsweg = zw == null ? Zahlungsweg.STANDARD : zw;

    FaelligerPosten p = new FaelligerPosten(z, z.getMitglied(), zahler,
        zahlungsweg, z.getFaelligkeit(), einzugstag, z.getBetrag(),
        z.getBuchungstext(), getHinweis(z, zahler, zahlungsweg));
    posten.add(p);

    if (p.hasHinweis())
    {
      anzahlMitHinweis++;
      return;
    }
    anzahlAbzurechnen++;
    if (!p.isLastschrift())
    {
      anzahlOhneLastschrift++;
    }
    else
    {
      einzugstage.add(einzugstag);
      lastschriften.add(einzugstag.getTime() + "-"
          + (zusammenfassen ? zahler.getID() : "z" + z.getID()));
      summeLastschriften = summeLastschriften.add(z.getBetrag());
    }
  }

  private String getHinweis(Zusatzbetrag z, Mitglied zahler, int zahlungsweg)
      throws RemoteException
  {
    List<String> hinweise = new ArrayList<>();
    if (ZusatzbetragUtil.isMehrfachUeberfaellig(z, sendehorizont))
    {
      hinweise.add(MEHRFACH_UEBERFAELLIG);
    }
    if (zahlungsweg == Zahlungsweg.BASISLASTSCHRIFT)
    {
      String fehler = ZusatzbetragUtil.getLastschriftFehler(zahler);
      if (fehler != null)
      {
        hinweise.add(fehler);
      }
    }
    return hinweise.isEmpty() ? null : String.join("; ", hinweise);
  }

  /**
   * @return alle Posten, nach Einzugstag und Fälligkeit sortiert, auch die mit
   *         Hinweis
   */
  public List<FaelligerPosten> getPosten()
  {
    return Collections.unmodifiableList(posten);
  }

  /**
   * @return der letzte Einzugstag, dessen Posten in der Liste stehen
   */
  public Date getSendehorizont()
  {
    return new Date(sendehorizont.getTime());
  }

  /**
   * @return Anzahl der Posten ohne Hinweis, mit jedem Zahlungsweg
   */
  public int getAnzahlAbzurechnen()
  {
    return anzahlAbzurechnen;
  }

  /**
   * @return Anzahl der Posten ohne Hinweis, die nicht per Lastschrift
   *         eingezogen werden
   */
  public int getAnzahlOhneLastschrift()
  {
    return anzahlOhneLastschrift;
  }

  /**
   * @return Anzahl der Posten, die von Hand zu klären sind
   */
  public int getAnzahlMitHinweis()
  {
    return anzahlMitHinweis;
  }

  /**
   * @return Anzahl der Einzugstage mit mindestens einer Lastschrift
   */
  public int getAnzahlEinzuege()
  {
    return einzugstage.size();
  }

  /**
   * @return Anzahl der Lastschriften aus den Posten ohne Hinweis
   */
  public int getAnzahlLastschriften()
  {
    return lastschriften.size();
  }

  /**
   * @return Summe der Lastschriften aus den Posten ohne Hinweis
   */
  public BigDecimal getSummeLastschriften()
  {
    return summeLastschriften;
  }

  /**
   * @return die Liste in einem Satz, z. B. "Fällig bis 08.12.2026: 3 Einzüge,
   *         21 Lastschriften, 930,00 EUR"
   */
  public String getZusammenfassung()
  {
    String bis = new JVDateFormatTTMMJJJJ().format(sendehorizont);
    List<String> teile = new ArrayList<>();
    if (getAnzahlLastschriften() > 0)
    {
      teile.add(getAnzahlEinzuege() == 1 ? "1 Einzug"
          : getAnzahlEinzuege() + " Einzüge");
      teile.add(getAnzahlLastschriften() == 1 ? "1 Lastschrift"
          : getAnzahlLastschriften() + " Lastschriften");
      teile.add(Einstellungen.BIGDECIMALFORMAT.format(summeLastschriften) + " "
          + Einstellungen.CURRENCY);
    }
    if (anzahlOhneLastschrift > 0)
    {
      teile.add(anzahlOhneLastschrift + " Posten ohne Lastschrift");
    }
    if (anzahlMitHinweis > 0)
    {
      teile.add(anzahlMitHinweis + " Posten mit Hinweis");
    }
    if (teile.isEmpty())
    {
      return "Bis " + bis + " ist nichts fällig.";
    }
    return "Fällig bis " + bis + ": " + String.join(", ", teile);
  }
}
