package services

import play.api.Configuration
import play.api.libs.json.{JsValue, Json}
import play.api.libs.ws.WSClient

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}


@Singleton
class CommentaryService @Inject() (wsclient: WSClient,config: Configuration)(implicit ec:ExecutionContext) {

  private val apiKey:String=config.get[String]("gemini.api.key")
  private val model:String=config.get[String]("gemini.model")

  private def url: String =
    s"https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

  private def buildPrompt(homeClub:String,awayClub:String,homeScore:Int, awayScore:Int,venue:String):String={
    s"""Write a 2-sentence football match commentary for this result.
       |
       |Home team: $homeClub
       |Away team: $awayClub
       |Final score: $homeScore - $awayScore
       |Venue: $venue
       |
       |Keep it energetic, like a TV commentator. No hashtags, no markdown.
       |""".stripMargin
  }

   def generate(homeClub:String,awayClub:String,homeScore:Int, awayScore:Int,venue:String):Future[String]={
    val prompt = buildPrompt(homeClub, awayClub, homeScore, awayScore, venue)
    val body:JsValue= Json.obj(
        "contents"-> Json.arr(
          Json.obj(
            "parts"->Json.arr(Json.obj("text"->prompt))
          )
        )
    )

    wsclient.url(url)
      .addHttpHeaders("Content-Type"->"application/json")
      .post(body)
      .map{ response=>
        (response.json\"candidates"\0\"content"\"parts"\0\"text")
          .asOpt[String]
          .getOrElse("No commentary generated")
      }
  }

}
