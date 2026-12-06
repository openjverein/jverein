/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 *  even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.keys;

/** Einstellbare Anzahl der Geschäftsjahre in der Jahresvergleichsauswahl. */
public class JahresvergleichHorizont implements KeyEnum
{
  public static final int JAHRE_10 = 10;

  public static final int JAHRE_20 = 20;

  public static final int JAHRE_50 = 50;

  public static final int JAHRE_100 = 100;

  private static final JahresvergleichHorizont[] LIST = {
      new JahresvergleichHorizont(JAHRE_10),
      new JahresvergleichHorizont(JAHRE_20),
      new JahresvergleichHorizont(JAHRE_50),
      new JahresvergleichHorizont(JAHRE_100) };

  private final int key;

  public JahresvergleichHorizont(int key)
  {
    this.key = key;
  }

  public static JahresvergleichHorizont[] getList()
  {
    return LIST.clone();
  }

  public static boolean isValid(int key)
  {
    for (JahresvergleichHorizont horizont : LIST)
    {
      if (horizont.key == key)
      {
        return true;
      }
    }
    return false;
  }

  @Override
  public int getKey()
  {
    return key;
  }

  public String getText()
  {
    return key + " Geschäftsjahre";
  }

  @Override
  public String toString()
  {
    return getText();
  }

  @Override
  public boolean equals(Object obj)
  {
    return obj instanceof JahresvergleichHorizont
        && ((JahresvergleichHorizont) obj).key == key;
  }

  @Override
  public int hashCode()
  {
    return key;
  }
}
