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
package de.jost_net.JVerein.server.DDLTool.Updates;

import java.sql.Connection;

import de.jost_net.JVerein.server.DDLTool.AbstractDDLUpdate;
import de.jost_net.JVerein.server.DDLTool.Column;
import de.jost_net.JVerein.server.DDLTool.Index;
import de.jost_net.JVerein.server.DDLTool.Table;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class Update0526 extends AbstractDDLUpdate
{
  public Update0526(String driver, ProgressMonitor monitor, Connection conn)
  {
    super(driver, monitor, conn);
  }

  @Override
  public void run() throws ApplicationException
  {
    Table table = new Table("ueberweisung");

    Column id = new Column("id", COLTYPE.BIGINT, 4, null, false, true);
    table.add(id);
    table.setPrimaryKey(id);

    Column abrechnungslauf = new Column("abrechnungslauf", COLTYPE.BIGINT, 4,
        null, true, false);
    table.add(abrechnungslauf);

    Column mitglied = new Column("mitglied", COLTYPE.BIGINT, 4, null, true,
        false);
    table.add(mitglied);

    table.add(new Column("iban", COLTYPE.VARCHAR, 34, null, true, false));
    table.add(new Column("bic", COLTYPE.VARCHAR, 11, null, false, false));
    table.add(new Column("betrag", COLTYPE.DECIMAL, 15, null, true, false));
    table.add(new Column("verwendungszweck", COLTYPE.VARCHAR, 140, null, true,
        false));
    table.add(
        new Column("kontoinhaber", COLTYPE.VARCHAR, 255, null, true, false));

    execute(createTable(table));

    Index idx = new Index("ixUeberweisungMitglied", false);
    idx.add(mitglied);
    execute(idx.getCreateIndex("ueberweisung"));
    execute(createForeignKey("fkUeberweisungMitglied", "ueberweisung",
        "mitglied", "mitglied", "id", "CASCADE", "RESTRICT"));

    idx = new Index("ixUeberweisungAbrechnungslauf", false);
    idx.add(abrechnungslauf);
    execute(idx.getCreateIndex("ueberweisung"));
    execute(createForeignKey("fkUeberweisungAbrechnungslauf", "ueberweisung",
        "abrechnungslauf", "abrechnungslauf", "id", "CASCADE", "RESTRICT"));
  }
}
