import SwiftUI
import UIKit
import ComposeApp

/// Fork: Vyse-style poster glide between a poster card and the details page.
///
/// Opening: the screen and the tapped card are photographed and laid over the app (the card's spot
/// in the old screen is covered, so the poster isn't seen twice), the page is pushed without the
/// sideways slide, then the old screen fades away (sinking slightly) while the card's picture
/// glides (ease-in-out, like Flutter's Hero in Vyse) to where the page draws its poster. The
/// page's own poster stays hidden until the glide lands, then takes over.
///
/// Back button: the same in reverse (page fades, poster glides back into its card), through the
/// page's `navigationItem.backAction`. The swipe back keeps the normal iOS slide.
///
/// Whenever something isn't right (no plan from the tap, no window, a glide already running), it
/// falls back to the normal slide. Debug: Settings > Advanced > Debug Logs, category "PosterFlight".
@available(iOS 16.0, *)
@MainActor
final class PosterFlightAnimator {
    static let shared = PosterFlightAnimator()

    private struct Flight {
        let card: CGRect
        let cardCorner: CGFloat
        let target: CGRect
        let targetCorner: CGFloat
        let cardImageURL: String
        let cardFallbackURL: String?
        /// The real poster picture it flew in with (nil: it flew a photo of the card).
        var picture: UIImage?
    }

    private var flights: [UUID: Flight] = [:]
    private var overlay: UIView?

    private let openDuration: TimeInterval = 0.40
    private let backDuration: TimeInterval = 0.34
    /// Starts briskly and settles softly into place (close to Vyse's Hero glide).
    private let glideCurve = (CGPoint(x: 0.3, y: 0.0), CGPoint(x: 0.1, y: 1.0))
    /// The app's background (ContentView's nuvioBackgroundColor), to cover the card's old spot.
    private let pageBackground = UIColor(red: 0.051, green: 0.051, blue: 0.051, alpha: 1.0)

    private func log(_ message: String) {
        PosterFlight.shared.log(message: message)
    }

    // MARK: Opening

    /// Called by TabNavigationCoordinator.push. True when it pushed the page itself (with the glide).
    func push(_ route: AppRoute, coordinator: TabNavigationCoordinator) -> Bool {
        guard route is DetailRoute else {
            PosterFlight.shared.clear()
            return false
        }
        guard let plan = PosterFlight.shared.takePending(maxAgeMs: 1500) else { return false }
        guard overlay == nil else {
            PosterFlight.shared.clearFlyingCard()
            log("open: a glide is already running, normal slide")
            return false
        }
        guard let window = Self.keyWindow() else {
            PosterFlight.shared.clearFlyingCard()
            log("open: no window, normal slide")
            return false
        }
        let flight = Flight(
            card: CGRect(x: plan.cardX, y: plan.cardY, width: plan.cardWidth, height: plan.cardHeight),
            cardCorner: CGFloat(plan.cardCorner),
            target: CGRect(x: plan.targetX, y: plan.targetY, width: plan.targetWidth, height: plan.targetHeight),
            targetCorner: CGFloat(plan.targetCorner),
            cardImageURL: plan.cardImageUrl,
            cardFallbackURL: plan.cardFallbackUrl,
            picture: nil
        )
        guard window.bounds.intersects(flight.card) else {
            PosterFlight.shared.clearFlyingCard()
            log("open: card is off screen, normal slide")
            return false
        }
        // Wait two frames so the card's TOP ribbon (hidden on tap) is gone from the photo. The
        // floating back button hides for those frames too: when the card sits under it (top-left),
        // it was photographed with the card and grew huge with the poster.
        let bar = Self.hideNavigationBar()
        let wrapper = RouteWrapper(route: route)
        let asked = CACurrentMediaTime()
        waitForPicture(flight: flight, asked: asked, attempt: 0) { [weak self, weak coordinator] picture in
            guard let self, let coordinator else {
                bar?.restore()
                PosterFlight.shared.clearFlyingCard()
                return
            }
            var flight = flight
            flight.picture = picture
            let waited = Int((CACurrentMediaTime() - asked) * 1000)
            if !self.startOpen(wrapper: wrapper, flight: flight, window: window, coordinator: coordinator, waitedMs: waited, bar: bar) {
                bar?.restore()
                PosterFlight.shared.clearFlyingCard()
                PosterFlight.shared.hidePagePoster(hidden: false)
                coordinator.path.append(wrapper)
            }
        }
        return true
    }

    /// Two frames at least (the ribbon and bars hide), then as soon as the real picture is ready,
    /// for up to about 0.2 s; after that it flies a photo of the card instead.
    private func waitForPicture(flight: Flight, asked: CFTimeInterval, attempt: Int, done: @escaping (UIImage?) -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + (attempt == 0 ? 0.034 : 0.016)) {
            let picture = PosterFlight.shared.flightPicture(cardImageUrl: flight.cardImageURL) as? UIImage
            // Stop waiting as soon as it's ready, or as soon as loading it has failed.
            if picture != nil || attempt >= 10 || PosterFlight.shared.flightPictureFailed(cardImageUrl: flight.cardImageURL) {
                done(picture)
            } else {
                self.waitForPicture(flight: flight, asked: asked, attempt: attempt + 1, done: done)
            }
        }
    }

    /// The real picture in a view that fills its frame like the page does (cropped to 2:3).
    private func pictureView(_ picture: UIImage) -> UIView {
        let view = UIImageView(image: picture)
        view.contentMode = .scaleAspectFill
        view.clipsToBounds = true
        return view
    }

    private func startOpen(
        wrapper: RouteWrapper,
        flight: Flight,
        window: UIWindow,
        coordinator: TabNavigationCoordinator,
        waitedMs: Int,
        bar: HiddenBars?
    ) -> Bool {
        guard overlay == nil else {
            log("open: a glide is already running, normal slide")
            return false
        }
        guard let screenShot = window.snapshotView(afterScreenUpdates: false),
              let posterShot = flight.picture.map(pictureView) ?? window.resizableSnapshotView(
                  from: flight.card,
                  afterScreenUpdates: false,
                  withCapInsets: .zero
              )
        else {
            log("open: couldn't photograph the screen, normal slide")
            return false
        }
        let realPicture = flight.picture != nil

        let container = UIView(frame: window.bounds)
        container.backgroundColor = .clear
        container.addSubview(screenShot)
        // Cover the card in the old screen: its picture is the one flying.
        let hole = UIView(frame: flight.card.insetBy(dx: -2, dy: -2))
        hole.backgroundColor = pageBackground
        hole.layer.cornerRadius = flight.cardCorner + 2
        screenShot.addSubview(hole)
        let holder = makeHolder(posterShot, frame: flight.card, corner: flight.cardCorner)
        // Full picture: its bottom melts into the page colour as it grows (same fade as the page),
        // which also hides the card's rounded bottom corners.
        let fullPicture = flight.targetCorner == 0 && flight.target.minX == 0
        let melt = makeMelt(in: holder)
        melt.alpha = 0
        container.addSubview(holder)
        window.addSubview(container)
        overlay = container

        PosterFlight.shared.hidePagePoster(hidden: true)
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            coordinator.path.append(wrapper)
        }
        // The new page's back button shows again (it's photographed nowhere).
        bar?.restore()
        flights[wrapper.id] = flight
        log("open: waited \(waitedMs) ms; flying \(realPicture ? "the REAL picture (\(Int(flight.picture?.size.width ?? 0))x\(Int(flight.picture?.size.height ?? 0)))" : "a PHOTO of the card (real picture not ready)\(bar.map { ", \($0.what) hidden for it" } ?? "")"); page pushed without the slide, poster gliding from \(Self.describe(flight.card)) to \(Self.describe(flight.target))")
        // A photo of the card has the card's rounded corners baked in, so its clip grows with them;
        // the real picture has none, so its corners simply go from the card's to the page's.
        let landingCorner = realPicture
            ? flight.targetCorner
            : max(flight.targetCorner, flight.cardCorner * flight.target.width / max(flight.card.width, 1))
        log("open: corners card \(Int(flight.cardCorner)) -> flying \(Int(landingCorner)) (page poster \(Int(flight.targetCorner))), no shadow, \(Int(openDuration * 1000)) ms" + (fullPicture ? ", full picture: growing to the full width, bottom melting into the page" : ""))

        let started = CACurrentMediaTime()
        // The old screen fades and sinks a little quicker than the poster travels.
        let fade = UIViewPropertyAnimator(duration: openDuration * 0.7, curve: .easeIn) {
            screenShot.alpha = 0
            screenShot.transform = CGAffineTransform(scaleX: 0.97, y: 0.97)
        }
        let glide = UIViewPropertyAnimator(
            duration: openDuration,
            controlPoint1: glideCurve.0,
            controlPoint2: glideCurve.1
        ) {
            holder.frame = flight.target
            // The card's photo keeps its own rounded corners as it grows, so the clip grows with
            // them. A smaller clip would show the dark background around the card's corners.
            // (Full picture: the top corners sit under the screen's own rounded corners and the
            // bottom ones melt away.)
            holder.subviews.first?.layer.cornerRadius = landingCorner
        }
        glide.addCompletion { [weak self] _ in
            // The page's poster takes over, then the flying copy goes away a frame later.
            PosterFlight.shared.hidePagePoster(hidden: false)
            PosterFlight.shared.clearFlyingCard()
            UIView.animate(withDuration: 0.08, delay: 0.02, options: [], animations: {
                holder.alpha = 0
            }, completion: { _ in
                container.removeFromSuperview()
                if self?.overlay === container { self?.overlay = nil }
                let ms = Int((CACurrentMediaTime() - started) * 1000)
                self?.log("open: poster landed, glide finished after \(ms) ms; page bottom colour now \(PosterFlight.shared.pageMeltText())")
            })
        }
        fade.startAnimation()
        glide.startAnimation()
        if fullPicture {
            // The page draws its first frame about 100 ms after the push; by a third of the glide it
            // has said what colour its bottom melts into (the "Dominant colour" setting can tint it).
            // Use that exact colour and fade start, so nothing changes when the poster lands.
            DispatchQueue.main.asyncAfter(deadline: .now() + openDuration * 0.3) { [weak self] in
                guard let self, holder.superview != nil else { return }
                let reported = PosterFlight.shared.pageMelt()
                self.paintMelt(melt, with: reported)
                let fadeIn = UIViewPropertyAnimator(duration: self.openDuration * 0.6, curve: .easeOut) {
                    melt.alpha = 1
                }
                fadeIn.startAnimation()
                if let reported {
                    self.log("open: bottom melting into the page's own colour rgb(\(Int(reported.red * 255)), \(Int(reported.green * 255)), \(Int(reported.blue * 255))), fade from \(Int(reported.start * 100))%")
                } else {
                    self.log("open: page hadn't drawn yet, bottom melting into the default dark (may change when it lands)")
                }
                // The page often works its colour out a moment later (Dominant colour): follow it
                // during the glide instead of jumping when the poster lands.
                self.followMelt(melt, holder: holder, from: reported, checksLeft: 4)
            }
        }
        removeOverlayLater(container)
        attachBackAction(wrapperID: wrapper.id, coordinator: coordinator, attempt: 0)
        return true
    }

    // MARK: Going back

    private func attachBackAction(wrapperID: UUID, coordinator: TabNavigationCoordinator, attempt: Int) {
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.06) { [weak self, weak coordinator] in
            guard let self, let coordinator else { return }
            guard coordinator.path.last?.id == wrapperID else { return }
            guard let navigation = Self.visibleNavigationController(),
                  navigation.viewControllers.count >= 2,
                  let page = navigation.topViewController
            else {
                if attempt < 6 {
                    self.attachBackAction(wrapperID: wrapperID, coordinator: coordinator, attempt: attempt + 1)
                } else {
                    self.log("back: couldn't find the page, back will slide normally")
                }
                return
            }
            page.navigationItem.backAction = UIAction { [weak self, weak coordinator] _ in
                guard let self, let coordinator else { return }
                self.back(wrapperID: wrapperID, coordinator: coordinator)
            }
            self.log("back: glide back is set up for this page")
        }
    }

    private func back(wrapperID: UUID, coordinator: TabNavigationCoordinator) {
        guard coordinator.path.last?.id == wrapperID else {
            log("back: this page isn't on top, normal back")
            coordinator.pop()
            return
        }
        guard let flight = flights[wrapperID], overlay == nil, let window = Self.keyWindow() else {
            log("back: no glide for this page, normal back")
            coordinator.pop()
            return
        }
        // Start from where the page's poster is now (the page may have been scrolled).
        var from = flight.target
        if let now = PosterFlight.shared.pagePosterRect() {
            from = CGRect(x: now.x, y: now.y, width: now.width, height: now.height)
        }
        guard from.maxY > 60, from.minY < window.bounds.height - 40 else {
            log("back: page scrolled past the poster, normal back")
            flights[wrapperID] = nil
            coordinator.pop()
            return
        }
        // The back button sits on top of the full picture: hide it for two frames so it isn't
        // photographed (it would shrink into the card with the poster), then glide.
        let bar = Self.hideNavigationBar()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.034) { [weak self, weak coordinator] in
            guard let self, let coordinator else {
                bar?.restore()
                return
            }
            self.glideBack(wrapperID: wrapperID, flight: flight, from: from, window: window, coordinator: coordinator, bar: bar)
        }
    }

    private func glideBack(
        wrapperID: UUID,
        flight: Flight,
        from: CGRect,
        window: UIWindow,
        coordinator: TabNavigationCoordinator,
        bar: HiddenBars?
    ) {
        guard coordinator.path.last?.id == wrapperID else {
            bar?.restore()
            log("back: this page closed while waiting, nothing to do")
            flights[wrapperID] = nil
            return
        }
        guard overlay == nil else {
            bar?.restore()
            log("back: a glide is already running, normal back")
            flights[wrapperID] = nil
            coordinator.pop()
            return
        }
        let backPicture = (PosterFlight.shared.backPicture(cardImageUrl: flight.cardImageURL, cardFallbackUrl: flight.cardFallbackURL) as? UIImage) ?? flight.picture
        guard let pageShot = window.snapshotView(afterScreenUpdates: false),
              let posterShot = backPicture.map(pictureView) ?? window.resizableSnapshotView(from: from, afterScreenUpdates: false, withCapInsets: .zero)
        else {
            bar?.restore()
            log("back: couldn't photograph the screen, normal back")
            coordinator.pop()
            return
        }

        let container = UIView(frame: window.bounds)
        container.addSubview(pageShot)
        let holder = makeHolder(posterShot, frame: from, corner: flight.targetCorner)
        // The real picture has no page fade on it: start with the page's fade and let it go as it shrinks.
        let backMelt: UIView? = backPicture != nil ? makeMelt(in: holder) : nil
        if let backMelt { paintMelt(backMelt, with: PosterFlight.shared.pageMelt()) }
        container.addSubview(holder)
        window.addSubview(container)
        overlay = container

        // The card stays empty until the poster is back in it.
        PosterFlight.shared.hideCard(imageUrl: flight.cardImageURL)
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            coordinator.pop()
        }
        bar?.restore() // the page underneath shows its own back button again
        flights[wrapperID] = nil
        log("back: page closed without the slide\(backPicture != nil ? ", flying the real picture" : (bar.map { ", photo (\($0.what) kept out)" } ?? ", photo")), poster gliding back to \(Self.describe(flight.card))")

        let started = CACurrentMediaTime()
        let fade = UIViewPropertyAnimator(duration: backDuration * 0.6, curve: .easeOut) {
            pageShot.alpha = 0
            pageShot.transform = CGAffineTransform(scaleX: 1.02, y: 1.02)
        }
        let glide = UIViewPropertyAnimator(
            duration: backDuration,
            controlPoint1: glideCurve.0,
            controlPoint2: glideCurve.1
        ) {
            holder.frame = flight.card
            holder.subviews.first?.layer.cornerRadius = flight.cardCorner
            backMelt?.alpha = 0
        }
        glide.addCompletion { [weak self] _ in
            PosterFlight.shared.hideCard(imageUrl: nil)
            UIView.animate(withDuration: 0.08, delay: 0.02, options: [], animations: {
                holder.alpha = 0
            }, completion: { _ in
                container.removeFromSuperview()
                if self?.overlay === container { self?.overlay = nil }
                let ms = Int((CACurrentMediaTime() - started) * 1000)
                self?.log("back: poster back in its card after \(ms) ms")
            })
        }
        fade.startAnimation()
        glide.startAnimation()
        removeOverlayLater(container)
    }

    // MARK: Helpers

    /// The flying picture, rounded. No shadow: it showed as dark edges around the corners and
    /// cost frames while moving.
    private func makeHolder(_ shot: UIView, frame: CGRect, corner: CGFloat) -> UIView {
        let holder = UIView(frame: frame)
        holder.backgroundColor = .clear
        let clip = UIView(frame: holder.bounds)
        clip.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        clip.layer.cornerRadius = corner
        clip.layer.cornerCurve = .continuous
        clip.clipsToBounds = true
        shot.frame = clip.bounds
        shot.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        clip.addSubview(shot)
        holder.addSubview(clip)
        return holder
    }

    /// The fade at the bottom of the full picture (matches ForkPosterTop's gradient on the default
    /// page colour).
    private func makeMelt(in holder: UIView) -> UIView {
        let clip = holder.subviews.first ?? holder
        let melt = MeltView(frame: clip.bounds)
        melt.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        melt.isUserInteractionEnabled = false
        paintMelt(melt, with: nil)
        clip.addSubview(melt)
        return melt
    }

    /// Re-reads the page's colour a few times during the glide and eases the fade to it if it changed.
    private func followMelt(_ melt: UIView, holder: UIView, from last: PosterFlightMelt?, checksLeft: Int) {
        guard checksLeft > 0 else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + openDuration * 0.15) { [weak self] in
            guard let self, holder.superview != nil else { return }
            let now = PosterFlight.shared.pageMelt()
            if let now, last == nil || abs(now.red - last!.red) + abs(now.green - last!.green) + abs(now.blue - last!.blue) > 0.01 {
                self.paintMelt(melt, with: now, animated: true)
                self.log("open: page colour changed during the glide, fade eased to rgb(\(Int(now.red * 255)), \(Int(now.green * 255)), \(Int(now.blue * 255)))")
                self.followMelt(melt, holder: holder, from: now, checksLeft: checksLeft - 1)
            } else {
                self.followMelt(melt, holder: holder, from: last, checksLeft: checksLeft - 1)
            }
        }
    }

    /// Same stops as ForkPosterTop's fade, in the page's colour (or the default dark).
    private func paintMelt(_ melt: UIView, with reported: PosterFlightMelt?, animated: Bool = false) {
        guard let gradient = melt.layer as? CAGradientLayer else { return }
        let color = reported.map {
            UIColor(red: CGFloat($0.red), green: CGFloat($0.green), blue: CGFloat($0.blue), alpha: 1)
        } ?? pageBackground
        let start = reported.map { NSNumber(value: $0.start) } ?? NSNumber(value: 0.86)
        let mid = reported.map { NSNumber(value: $0.strong) } ?? NSNumber(value: 0.95)
        let oldColors = gradient.colors
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        gradient.colors = [
            UIColor.black.withAlphaComponent(0.18).cgColor,
            UIColor.clear.cgColor,
            UIColor.clear.cgColor,
            color.withAlphaComponent(0.78).cgColor,
            color.cgColor,
        ]
        gradient.locations = [0, 0.12, start, mid, 1]
        if animated, let oldColors {
            let ease = CABasicAnimation(keyPath: "colors")
            ease.fromValue = oldColors
            ease.toValue = gradient.colors
            ease.duration = 0.18
            gradient.add(ease, forKey: "melt-colour")
        }
        CATransaction.commit()
    }

    /// Hides the bars that float over the content (the back button at the top, the tab bar at
    /// the bottom) for the photo, so a card under one of them isn't photographed with it.
    private static func hideNavigationBar() -> HiddenBars? {
        let navigation = visibleNavigationController()
        var nav: UINavigationBar? = navigation?.navigationBar
        if let shown = nav, shown.isHidden || shown.alpha == 0 { nav = nil }
        var tab: UITabBar? = navigation?.tabBarController?.tabBar
        if let shown = tab, shown.isHidden || shown.alpha == 0 { tab = nil }
        guard nav != nil || tab != nil else { return nil }
        let hidden = HiddenBars(nav: nav, navAlpha: nav?.alpha ?? 1, tab: tab, tabAlpha: tab?.alpha ?? 1)
        nav?.alpha = 0
        tab?.alpha = 0
        return hidden
    }

    /// Safety net: never leave the overlay on screen.
    private func removeOverlayLater(_ container: UIView) {
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [weak self] in
            guard container.superview != nil else { return }
            PosterFlight.shared.hidePagePoster(hidden: false)
            PosterFlight.shared.hideCard(imageUrl: nil)
            PosterFlight.shared.clearFlyingCard()
            Self.visibleNavigationController()?.navigationBar.alpha = 1
            Self.visibleNavigationController()?.tabBarController?.tabBar.alpha = 1
            container.removeFromSuperview()
            if self?.overlay === container { self?.overlay = nil }
            self?.log("safety: removed a glide overlay that was still on screen")
        }
    }

    private static func describe(_ rect: CGRect) -> String {
        "\(Int(rect.width))x\(Int(rect.height)) at (\(Int(rect.minX)), \(Int(rect.minY)))"
    }

    static func keyWindow() -> UIWindow? {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first { $0.isKeyWindow }
    }

    /// The navigation controller of the tab on screen (the one with the most pages).
    static func visibleNavigationController() -> UINavigationController? {
        guard let root = keyWindow()?.rootViewController else { return nil }
        var best: UINavigationController?
        func visit(_ controller: UIViewController) {
            if let navigation = controller as? UINavigationController,
               navigation.view.window != nil,
               !navigation.view.isHidden,
               navigation.viewControllers.count > (best?.viewControllers.count ?? 0) {
                best = navigation
            }
            controller.children.forEach(visit)
            if let presented = controller.presentedViewController {
                visit(presented)
            }
        }
        visit(root)
        return best
    }
}

/// A view whose own layer is a gradient, so it stretches with the flying picture.
private final class MeltView: UIView {
    override class var layerClass: AnyClass { CAGradientLayer.self }
}

/// Bars hidden for a glide's photo, and how to show them again exactly as they were.
private struct HiddenBars {
    let nav: UINavigationBar?
    let navAlpha: CGFloat
    let tab: UITabBar?
    let tabAlpha: CGFloat

    var what: String {
        [nav != nil ? "the back button" : nil, tab != nil ? "the tab bar" : nil].compactMap { $0 }.joined(separator: " and ")
    }

    func restore() {
        nav?.alpha = navAlpha
        tab?.alpha = tabAlpha
    }
}
