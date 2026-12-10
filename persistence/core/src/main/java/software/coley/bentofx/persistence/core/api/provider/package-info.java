/**
 * Provider interfaces for the persistence API, and the values they supply.
 *
 * <p>The package contains the following kinds of type.</p>
 *
 * <ul>
 * <li>Providers of application objects, such as its {@code Bento}s, the
 * content of its dockables, its stage icons, and its menu factories.</li>
 * <li>Providers of the format a layout is written in and the place it is
 * written to. Each is a {@code Candidate}, one of possibly several
 * implementations.</li>
 * <li>{@code DockingLayoutPersistenceProvider}, which provides layout savers
 * and restorers, and {@code LayoutCatalog}, which extends it with a catalog of
 * the stored layouts.</li>
 * <li>{@code DockingLayoutOwner}, the owner of an application's docking
 * layout.</li>
 * </ul>
 *
 * @author Phil Bryant
 */
package software.coley.bentofx.persistence.core.api.provider;
