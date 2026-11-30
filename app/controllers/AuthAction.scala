package controllers

import play.api.libs.json.Json
import play.api.mvc.Results.Unauthorized
import play.api.mvc.{ActionBuilderImpl, BodyParsers, Request, Result}
import services.AuthService

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class AuthAction @Inject()(override val parser: BodyParsers.Default,
                           authService: AuthService)(implicit override val executionContext: ExecutionContext) extends ActionBuilderImpl(parser) {

  override def invokeBlock[A](request: Request[A], block: Request[A] => Future[Result]): Future[Result] =
    extractToken(request) match {
      case Some(token) =>
        authService.verifyToken(token) match {
          case Some(_) =>
            block(request)

          case None =>
            Future.successful(Unauthorized(Json.obj("error" -> "Invalid token or expired token")))
        }
      case None =>
        Future.successful(
          Unauthorized(Json.obj("error" -> "missing Authorization header"))
        )

    }

  private def extractToken(request: Request[_]): Option[String] =
    request.headers.get("Authorization")
      .filter(_.startsWith("Bearer"))
      .map(_.substring("Bearer ".length))
}
