/*
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 */
package de.jost_net.JVerein.util;

import java.io.IOException;
import java.rmi.RemoteException;

import com.itextpdf.text.BadElementException;
import com.itextpdf.text.Image;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.Base64;

public class SpendenbescheinigungUtil
{
  private static final int UNTERSCHRIFT_BREITE = 400;
  private static final int UNTERSCHRIFT_HOEHE = 55;
  public static final String UNTERSCHRIFT_FEHLT = "Unterschrift fehlt! Bitte "
      + "unter Administration -> Einstellungen -> Spendenbescheinigungen "
      + "definieren.";

  public static Image getUnterschriftImage()
      throws ApplicationException, RemoteException
  {
    String unterschrift = (String) Einstellungen.getEinstellung(Property.UNTERSCHRIFT);
    if (unterschrift == null || unterschrift.isBlank())
    {
      throw new ApplicationException(UNTERSCHRIFT_FEHLT);
    }

    try
    {
      Image image = Image.getInstance(Base64.decode(unterschrift));
      image.scaleToFit(UNTERSCHRIFT_BREITE, UNTERSCHRIFT_HOEHE);
      return image;
    }
    catch (BadElementException | IOException | IllegalArgumentException e)
    {
      throw new ApplicationException(UNTERSCHRIFT_FEHLT, e);
    }
  }

  private SpendenbescheinigungUtil()
  {
  }
}
