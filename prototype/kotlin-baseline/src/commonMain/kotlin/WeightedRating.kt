fun weightedRating(rating: Double, votes: Int): Double =
    if (votes <= 0 || rating !in 0.0..10.0) 6.5 else (rating * votes + 650.0) / (votes + 100.0)
