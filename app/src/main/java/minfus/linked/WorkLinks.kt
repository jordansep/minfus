package minfus.linked

import kotlinx.serialization.Serializable
import tachiyomi.domain.manga.model.Manga

/**
 * A page of an extension. Source and URL name the same page whatever its database id, which changes when the page's
 * row is cleared or a backup is restored.
 */
@Serializable
data class PageRef(val sourceId: Long, val url: String)

fun Manga.toPageRef() = PageRef(sourceId = source, url = url)

/** A page joined to a library work, with the page's title to recreate its row if it was cleared. */
@Serializable
data class LinkedPage(val page: PageRef, val title: String, val work: PageRef)

/** A page the owner said isn't the given work, by answering No, undoing the link or unlinking it. */
@Serializable
data class RefusedPage(val page: PageRef, val work: PageRef)

/** The pages linked to library works, the pages refused for them, and the linked pages whose last update failed. */
@Serializable
data class WorkLinks(
    val linked: List<LinkedPage> = emptyList(),
    val refused: Set<RefusedPage> = emptySet(),
    val failing: Set<PageRef> = emptySet(),
) {

    fun workOf(page: PageRef): PageRef? = linked.firstOrNull { it.page == page }?.work

    fun pagesOf(work: PageRef): List<LinkedPage> = linked.filter { it.work == work }

    /** Either way round, as each of the two can be the page you browse once the other is your work. */
    fun isRefused(page: PageRef, work: PageRef): Boolean {
        return RefusedPage(page, work) in refused || RefusedPage(work, page) in refused
    }

    /** Joins [page] to [work], replacing a link to a work that has since left the library. */
    fun link(page: PageRef, title: String, work: PageRef): WorkLinks {
        val otherLinks = linked.filterNot { it.page == page }
        return copy(linked = otherLinks + LinkedPage(page, title, work))
    }

    /** Removes the link and refuses the page, so it isn't marked or linked to that work again. */
    fun unlink(page: PageRef, work: PageRef): WorkLinks {
        val otherLinks = linked.filterNot { it.page == page && it.work == work }
        return copy(linked = otherLinks, failing = failing - page).refuse(page, work)
    }

    /** Records whether the library update of the linked [page] worked; a failing page isn't chosen to continue reading. */
    fun recordUpdate(page: PageRef, succeeded: Boolean): WorkLinks {
        return copy(failing = if (succeeded) failing - page else failing + page)
    }

    fun refuse(page: PageRef, work: PageRef): WorkLinks = copy(refused = refused + RefusedPage(page, work))

    /**
     * Records that no two of these library works are the same, and removes any link between them: a linked page saved
     * in the library is a work too, and its link would count again once it left.
     */
    fun refuseEachOther(works: List<PageRef>): WorkLinks {
        val refusedPairs = works.flatMapIndexed { index, work ->
            works.drop(index + 1).map { otherWork -> RefusedPage(page = otherWork, work = work) }
        }
        val (linksBetweenThem, otherLinks) = linked.partition { it.page in works && it.work in works }
        return copy(
            linked = otherLinks,
            refused = refused + refusedPairs,
            failing = failing - linksBetweenThem.map { it.page }.toSet(),
        )
    }

    /**
     * Makes [mergedPages], library works until now, linked pages of [kept], which inherits their linked pages and what
     * was refused for them.
     */
    fun merge(kept: PageRef, mergedPages: List<LinkedPage>): WorkLinks {
        val mergedWorks = mergedPages.map { it.page }.toSet()
        val (mergedLinks, otherLinks) = linked.partition { it.page in mergedWorks || it.work in mergedWorks }
        val inheritedLinks = mergedLinks
            .filter { it.page != kept && it.page !in mergedWorks }
            .map { it.copy(work = kept) }
        val linkedAfterMerge = otherLinks + mergedPages + inheritedLinks

        val pagesOfKept = linkedAfterMerge.filter { it.work == kept }.map { it.page }.toSet()
        val inheritedRefusals = refused.map { (page, work) ->
            RefusedPage(
                page = if (page in mergedWorks) kept else page,
                work = if (work in mergedWorks) kept else work,
            )
        }
        val refusedAfterMerge = (refused + inheritedRefusals)
            .filterNot { it.page == it.work || (it.work == kept && it.page in pagesOfKept) }
            .toSet()
        return copy(linked = linkedAfterMerge, refused = refusedAfterMerge)
    }

    /** Puts back the links and refusals [works] had in [before], leaving those of any other work as they are now. */
    fun restore(before: WorkLinks, works: Set<PageRef>): WorkLinks {
        val restoredLinks = before.linked.filter { it.page in works || it.work in works }
        val restoredPages = restoredLinks.map { it.page }.toSet()
        val otherLinks = linked.filterNot { it.page in works || it.work in works || it.page in restoredPages }

        val restoredRefusals = before.refused.filter { it.page in works || it.work in works }
        val otherRefusals = refused.filterNot { it.page in works || it.work in works }
        return copy(linked = otherLinks + restoredLinks, refused = (otherRefusals + restoredRefusals).toSet())
    }

    /**
     * Adds the links and refusals of a backup. Where they disagree these win, except a link to a work outside
     * [libraryWorks] when the backup links the page to one in it.
     */
    fun addBackup(backup: WorkLinks, libraryWorks: Set<PageRef>): WorkLinks {
        val addedLinks = backup.linked.distinctBy { it.page }.filter { (page, _, work) ->
            val currentWork = workOf(page)
            val isFreeToLink = currentWork == null || (currentWork !in libraryWorks && work in libraryWorks)
            isFreeToLink && !isRefused(page, work)
        }
        val addedPages = addedLinks.map { it.page }.toSet()
        val keptLinks = linked.filterNot { it.page in addedPages }

        val keptPairs = keptLinks.map { setOf(it.page, it.work) }.toSet()
        val addedRefusals = backup.refused.filterNot { setOf(it.page, it.work) in keptPairs }
        return copy(linked = keptLinks + addedLinks, refused = refused + addedRefusals)
    }

    companion object {
        val EMPTY = WorkLinks()
    }
}

/** What the manga page of a page shows about links. */
sealed interface PageLinkState {

    data object None : PageLinkState

    /** The page is your work, saved in the library, with the pages linked to it. */
    data class Work(val linkedPages: List<LinkedPage>) : PageLinkState

    data class Linked(val work: TitleEntry) : PageLinkState

    /** A firm match that isn't linked yet: opening the page links it. */
    data class Firm(val work: TitleEntry) : PageLinkState

    /** A possible match that isn't linked yet: opening the page asks whether it's the work. */
    data class Possible(val work: TitleEntry) : PageLinkState
}

/**
 * How a page seen while browsing relates to the library and to your lists, once its links and refusals are taken into
 * account. The library goes first, except when only your lists have a firm match.
 */
fun recognize(matcher: TitleMatcher, links: WorkLinks, page: PageRef, title: String): TitleMatch? {
    val linkedWork = linkedWorkOf(matcher, links, page)
    if (linkedWork != null) return TitleMatch.Exact(linkedWork.mangaId, linkedWork.chapter)

    val libraryMatch = unrefusedMatch(matcher, links, page, title)
    if (libraryMatch is TitleMatch.Exact) return libraryMatch

    val followedMatch = matcher.matchFollowed(title)
    return if (libraryMatch == null || followedMatch?.isFirm == true) followedMatch else libraryMatch
}

fun pageLinkState(
    matcher: TitleMatcher,
    links: WorkLinks,
    page: PageRef,
    title: String,
    isFavorite: Boolean,
): PageLinkState {
    if (isFavorite) return PageLinkState.Work(linkedPagesOutsideLibrary(links.pagesOf(page), matcher))

    val linkedWork = linkedWorkOf(matcher, links, page)
    if (linkedWork != null) return PageLinkState.Linked(linkedWork)

    return when (val match = recognize(matcher, links, page, title)) {
        is TitleMatch.Exact -> PageLinkState.Firm(matcher.workOf(match))
        is TitleMatch.Possible -> PageLinkState.Possible(matcher.workOf(match))
        is TitleMatch.Followed, null -> PageLinkState.None
    }
}

/**
 * The linked pages whose work is in the library; the others wait for their work to return. A linked page saved in the
 * library itself counts as a work of its own instead.
 */
fun linkedPagesInLibrary(links: WorkLinks, matcher: TitleMatcher): List<LinkedPage> {
    val pagesWithWork = links.linked.filter { matcher.entry(it.work) != null }
    return linkedPagesOutsideLibrary(pagesWithWork, matcher)
}

private fun linkedPagesOutsideLibrary(linkedPages: List<LinkedPage>, matcher: TitleMatcher): List<LinkedPage> {
    return linkedPages.filter { matcher.entry(it.page) == null }
}

/** The work [page] is linked to, while that work is in the library. */
fun linkedWorkOf(matcher: TitleMatcher, links: WorkLinks, page: PageRef): TitleEntry? {
    val work = links.workOf(page) ?: return null
    return matcher.entry(work)
}

private fun unrefusedMatch(
    matcher: TitleMatcher,
    links: WorkLinks,
    page: PageRef,
    title: String,
): TitleMatch.InLibrary? {
    val match = matcher.match(title) ?: return null
    val matchedWork = matcher.workOf(match)
    // A page that just left the library matches itself until the index is rebuilt
    val isItself = matchedWork.page == page
    return match.takeUnless { isItself || links.isRefused(page, matchedWork.page) }
}
