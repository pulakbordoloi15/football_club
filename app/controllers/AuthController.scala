package controllers

import models.{AuthCredentials, User}
import play.api.libs.json.{JsError, JsSuccess, JsValue, Json}
import play.api.libs.json.OFormat.oFormatFromReadsAndOWrites
import play.api.mvc.{AbstractController, Action, ControllerComponents}
import repositories.UserRepository
import services.AuthService

import java.time.Instant
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class AuthController @Inject()(cc:ControllerComponents,userRepo: UserRepository,authService:AuthService)(implicit ec:ExecutionContext) extends AbstractController(cc){

  //POST (register)
  def register():Action[JsValue]=Action.async(parse.json){request=>
    request.body.validate[AuthCredentials] match {
      case JsSuccess(creds, _)=>

        userRepo.findByEmail(creds.email).flatMap{

          case Some(_)=>
            Future.successful(BadRequest(Json.obj("error"->"User already registered")))


            case None=>
            val hashed= authService.hashPassword(creds.password)

            //Building a new user
            val newUser= User(id=None,email=creds.email,
              password = hashed, createdAt = Instant.now())

            userRepo.create(newUser).map{created=>
              val token=authService.generateToken(created.id.get,created.email)
              Created(Json.obj("token"->token))
            }
        }

      case JsError(errors)=>Future.successful(BadRequest(JsError.toJson(errors)))

    }
  }

  def login():Action[JsValue]=Action.async(parse.json){request=>
    request.body.validate[AuthCredentials] match {
      case JsError(errors)=>Future.successful(BadRequest(JsError.toJson(errors)))

      case JsSuccess(creds, _)=>

        userRepo.findByEmail(creds.email).map{

          case None=>Unauthorized(Json.obj("error"-> "invalid credentials"))

          case Some(user) if !authService.verifyPassword(creds.password,user.password)=> Unauthorized(Json.obj("error"-> "invalid credentials"))

          case  Some(user)=>
            val token=authService.generateToken(user.id.get,user.email)
            Ok(Json.obj("token" -> token))

        }
    }

  }
}
