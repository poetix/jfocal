/**
 * Optic interfaces and the {@link jfocal.Focus @Focus} annotation.
 *
 * <p>The optic hierarchy is:
 *
 * <pre>
 * Traversal&lt;S, A&gt;        zero or more foci
 *   └ Affine&lt;S, A&gt;       zero or one focus
 *       ├ Lens&lt;S, A&gt;     exactly one focus
 *       └ Prism&lt;S, A&gt;    zero or one focus, and A can be turned back into S
 * </pre>
 *
 * <p>{@code then} composes two optics. The result is the weaker of the two kinds:
 * lens·lens is a lens, prism·prism is a prism, lens·prism is affine, anything·traversal is a traversal.
 *
 * <p>No optic interface declares a zero-argument instance method. Generated path classes use
 * zero-argument methods to navigate (one per record component), so the two can never clash.
 */
@NullMarked
package jfocal;

import org.jspecify.annotations.NullMarked;
