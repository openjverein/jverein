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
import java.util.Calendar;
import java.util.Date;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.io.Bankarbeitstage;

/**
 * Termine der Fälligkeitsliste: bis zu welchem Tag Posten aufgenommen werden
 * und an welchem Tag ein Posten eingezogen wird. Gezählt wird in
 * Bankarbeitstagen wie beim Fälligkeitsvorschlag der Abrechnung.
 */
public class Einzugstermine
{
  private final Bankarbeitstage bankarbeitstage = new Bankarbeitstage();

  private final Date fruehesterEinzugstag;

  private final Date sendehorizont;

  /**
   * @param heute
   *          der Tag, ab dem gezählt wird. Ist er kein Bankarbeitstag, wird ab
   *          dem nächsten Bankarbeitstag gezählt.
   * @param mindestvorlauf
   *          so viele Bankarbeitstage vor dem Einzugstag muss ein Auftrag
   *          spätestens bei der Bank sein
   * @param puffer
   *          so viele Bankarbeitstage wird zusätzlich vorausgeschaut
   */
  public Einzugstermine(Date heute, int mindestvorlauf, int puffer)
  {
    fruehesterEinzugstag = addBankarbeitstage(heute, mindestvorlauf);
    sendehorizont = addBankarbeitstage(heute, mindestvorlauf + puffer);
  }

  /**
   * @return die Termine ab heute mit Vorlauf und Puffer aus den Einstellungen
   */
  public static Einzugstermine abHeute() throws RemoteException
  {
    return new Einzugstermine(new Date(),
        1 + (Integer) Einstellungen.getEinstellung(Property.SEPADATUMOFFSET),
        (Integer) Einstellungen
            .getEinstellung(Property.FAELLIGKEITSLISTE_PUFFER));
  }

  /**
   * @return der erste Tag, zu dem die Bank einen heute eingereichten Auftrag
   *         noch annimmt
   */
  public Date getFruehesterEinzugstag()
  {
    return new Date(fruehesterEinzugstag.getTime());
  }

  /**
   * @return der letzte Einzugstag, dessen Posten in die Fälligkeitsliste
   *         gehören
   */
  public Date getSendehorizont()
  {
    return new Date(sendehorizont.getTime());
  }

  /**
   * @param faelligkeit
   *          Fälligkeit eines Postens
   * @return der Tag, an dem der Posten eingezogen wird: die Fälligkeit oder,
   *         wenn sie kein Bankarbeitstag ist, der nächste Bankarbeitstag.
   *         Nimmt die Bank diesen Tag nicht mehr an, ist es der früheste
   *         Einzugstag.
   */
  public Date getEinzugstag(Date faelligkeit)
  {
    Date einzugstag = addBankarbeitstage(faelligkeit, 0);
    if (einzugstag.before(fruehesterEinzugstag))
    {
      return getFruehesterEinzugstag();
    }
    return einzugstag;
  }

  private Date addBankarbeitstage(Date start, int anzahl)
  {
    Calendar cal = Calendar.getInstance();
    cal.setTime(start);
    cal.set(Calendar.HOUR_OF_DAY, 0);
    cal.set(Calendar.MINUTE, 0);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    return bankarbeitstage.getCalendar(cal, anzahl).getTime();
  }
}
