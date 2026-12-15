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
import java.util.Date;

import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Zusatzbetrag;

/**
 * Ein Eintrag der {@link Faelligkeitsliste}: ein Zusatzbetrag, der demnächst
 * abzurechnen ist.
 */
public class FaelligerPosten
{
  private final Zusatzbetrag zusatzbetrag;

  private final Mitglied mitglied;

  private final Mitglied zahler;

  private final int zahlungsweg;

  private final Date faelligkeit;

  private final Date einzugstag;

  private final BigDecimal betrag;

  private final String buchungstext;

  private final String hinweis;

  FaelligerPosten(Zusatzbetrag zusatzbetrag, Mitglied mitglied,
      Mitglied zahler, int zahlungsweg, Date faelligkeit, Date einzugstag,
      BigDecimal betrag, String buchungstext, String hinweis)
  {
    this.zusatzbetrag = zusatzbetrag;
    this.mitglied = mitglied;
    this.zahler = zahler;
    this.zahlungsweg = zahlungsweg;
    this.faelligkeit = faelligkeit;
    this.einzugstag = einzugstag;
    this.betrag = betrag;
    this.buchungstext = buchungstext;
    this.hinweis = hinweis;
  }

  public Zusatzbetrag getZusatzbetrag()
  {
    return zusatzbetrag;
  }

  public Mitglied getMitglied()
  {
    return mitglied;
  }

  public Mitglied getZahler()
  {
    return zahler;
  }

  /**
   * @return der Zahlungsweg als Schlüssel aus {@link Zahlungsweg}
   */
  public Integer getZahlungsweg()
  {
    return zahlungsweg;
  }

  public boolean isLastschrift()
  {
    return zahlungsweg == Zahlungsweg.BASISLASTSCHRIFT;
  }

  public Date getFaelligkeit()
  {
    return faelligkeit;
  }

  /**
   * @return der Tag, an dem der Posten eingezogen wird, siehe
   *         {@link Einzugstermine#getEinzugstag(Date)}
   */
  public Date getEinzugstag()
  {
    return einzugstag;
  }

  public BigDecimal getBetrag()
  {
    return betrag;
  }

  public String getBuchungstext()
  {
    return buchungstext;
  }

  /**
   * @return warum der Posten von Hand zu klären ist, oder null
   */
  public String getHinweis()
  {
    return hinweis;
  }

  /**
   * @return true, wenn der Posten von Hand zu klären ist: Der Zahler einer
   *         Lastschrift ist fehlerhaft, oder der Zusatzbetrag ist mehrfach
   *         überfällig.
   */
  public boolean hasHinweis()
  {
    return hinweis != null;
  }
}
